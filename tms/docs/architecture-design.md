# 08. Architecture Design

[07. Database Design](database-design.md) · [09. API and UI Design](api-ui-design.md) · [Guide](roadmap.md)

**Keep seat allocation inside one Spring Boot application and one PostgreSQL transaction.** The current project already builds a single executable. The missing part is a transaction that covers the capacity decision and insert together. Transcript generation has a different lifetime. The HTTP request can finish while a worker prepares the document.

## Current application

The [parent build](../pom.xml) selects Java 25 and Spring Boot 4.1.2. [TmsApiApplication](../tms-api/src/main/java/et/tms/api/TmsApiApplication.java) scans components across `et.tms`, entities in `et.tms.domain` and repositories in `et.tms.infrastructure.repository`. The four Maven modules ship together as a modular monolith.

| Module | Responsibility in this project | Internal dependencies |
| --- | --- | --- |
| [tms-domain](../tms-domain/pom.xml) | Five JPA entities, associations and student auditing metadata | None |
| [tms-application](../tms-application/pom.xml) | Course service, commands, queries, handlers, validation, result types and persistence interfaces | Domain |
| [tms-infrastructure](../tms-infrastructure/pom.xml) | JPA adapters, projections, migrations, seeders, course cache, job store and worker | Application, Domain |
| [tms-api](../tms-api/pom.xml) | Boot startup, controllers, HTTP versioning, security, traffic limits and error translation | Application, Infrastructure, Domain |

Arrows here show runtime calls. An application handler calls an interface it owns. Spring supplies the infrastructure implementation.

```mermaid
flowchart TD
    Client["Client"] --> MVC["Filters, interceptors and controllers"]
    subgraph JVM["TMS Spring Boot process"]
        MVC --> Enroll["EnrollStudentHandler"]
        MVC --> Read["ListCoursesHandler / GetCourseHandler"]
        Read --> Cache["CaffeineCachedCourses"]
        Cache --> Catalog["CourseService"]
        Enroll --> Catalog
        Enroll --> Registry["JpaEnrollmentRegistry"]
        MVC --> Roster["CourseEnrollmentService"]
        MVC --> Students["JpaStudentUseCases / JpaRegistrarQueries"]
        MVC --> Request["RequestTranscriptHandler"]
        Request --> Registry
        Request --> Store["InMemoryTranscriptStatusStore"]
        Request --> Queue["BoundedTranscriptQueue"]
        Queue --> Worker["TranscriptWorker"]
        Worker --> Store
        MVC --> Store
        Catalog --> JPA["Spring Data JPA"]
        Registry --> JPA
        Roster --> JPA
        Students --> JPA
    end
    JPA --> DB[("PostgreSQL")]
```

The API uses several call paths. [Course roster reads](../tms-api/src/main/java/et/tms/api/course/CourseEnrollmentController.java) inject an infrastructure service directly. [Student](../tms-api/src/main/java/et/tms/api/student/StudentController.java) and [registrar](../tms-api/src/main/java/et/tms/api/registrar/RegistrarController.java) controllers depend on application interfaces. Only implementations of [RequestHandler](../tms-application/src/main/java/et/tms/application/pipeline/) get the logging and validation aspects around `handle`. Other endpoints can use MVC `@Valid` and service checks.

## Request path and access

1. [RequestLoggingFilter](../tms-api/src/main/java/et/tms/api/web/RequestLoggingFilter.java) accepts a valid `X-Correlation-Id` or generates one, echoes it and logs the method, path, status and duration.
2. [SecurityConfig](../tms-api/src/main/java/et/tms/api/security/SecurityConfig.java) requires authentication on assessment routes and permits most other API requests. The training header supplies an identity with no roles. Method security is currently disabled. The admin annotation alone leaves the deleted-student list exposed.
3. [WebConfig](../tms-api/src/main/java/et/tms/api/web/WebConfig.java) selects API versions by path and registers audit logging, version headers, a rate limiter and the transcript submission gate in that order.
4. A controller translates input into a command or service call. The [enrollment controller](../tms-api/src/main/java/et/tms/api/enrollment/v2/EnrollmentsController.java) translates expected decisions from `Result` into HTTP responses. [ApiExceptionHandler](../tms-api/src/main/java/et/tms/api/error/ApiExceptionHandler.java) handles exceptions such as invalid requests, stale versions and queue overload.

**Release requirement for private data.** Resolve an authenticated account and check role plus record ownership before reads and writes. For trainers, check assignment to the requested offering. Enforce the same scope when polling and downloading a report. Keep the training filter and example data in development. Request logs alone cannot explain why an academic decision changed. Record that reason, the actor and affected revision with the change.

## Decision 1 · Make a seat reservation atomic

The current [booking handler](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentHandler.java) calls [CourseService.findByCode](../tms-application/src/main/java/et/tms/application/course/CourseService.java) for a count, then [JpaEnrollmentRegistry](../tms-infrastructure/src/main/java/et/tms/infrastructure/adapter/JpaEnrollmentRegistry.java) for existence, duplication and insertion. The normal request has several transactions. The course lookup bypasses the browse cache but another booking can commit between the read and the insert.

**Proposed change.** Keep HTTP mapping and input validation outside the allocation transaction. Introduce one application operation for reservation and implement its locking reads through JPA. Use the [database lock order](database-design.md#reserve-the-last-seat-in-one-transaction) for every writer of seats.

```mermaid
sequenceDiagram
    participant A as Meron's request
    participant DB as PostgreSQL
    participant B as Dawit's request
    A->>DB: Begin, lock course 12
    B->>DB: Begin, wait for course 12
    A->>DB: Lock learner, verify eligibility and duplicate, count 19
    A->>DB: Insert 701 and commit
    DB-->>A: Committed, invalidate cache and return 201
    DB-->>B: Lock acquired
    B->>DB: Lock learner, recheck conditions and count 20
    B->>DB: End without inserting
    DB-->>B: Return 409 course_full
```

After the offering migration, lock offering 301 instead of course 12. A different class can proceed independently. A capacity edit must use the same lock and recount. Keep the unique pair as a second defense. Translate a duplicate database violation after rollback into the published duplicate error, preserving other failures for diagnosis.

## Decision 2 · Cache catalog reads, verify writes in PostgreSQL

[CacheConfig](../tms-infrastructure/src/main/java/et/tms/infrastructure/caching/CacheConfig.java) defines a local `courses` cache with at most 1,000 entries and a two-minute expiry after write. [Keys](../tms-infrastructure/src/main/java/et/tms/infrastructure/caching/CacheKeys.java) distinguish code lookups from pages by search, page, size, sort and direction.

| Event | Current behavior | Proposed acceptance check |
| --- | --- | --- |
| Browse a page or look up a v2 course by code | [Caffeine](../tms-infrastructure/src/main/java/et/tms/infrastructure/caching/CaffeineCachedCourses.java) loads a missing key and counts hits and misses. Numeric-ID detail reads go directly to the service. | A repeated search hits the cache. A changed sort gets its own page. |
| Book, update capacity or delete | Successful paths call `invalidate()`, which clears this instance's course cache. | Warm a page and detail, then book the last seat. Both must reflect the committed count on refresh. |
| Create a course | [Create](../tms-api/src/main/java/et/tms/api/course/CourseController.java) omits invalidation. A warm search can omit the new code until eviction. | Invalidate after commit for create as well. Exercise rollback and an overlapping read that might refill the old value. |

A second API instance gets its own cache, rate buckets and transcript store. Before deploying multiple instances, coordinate invalidation or remove cached seat counts from the availability display. Always check the seat under the database lock.

## Decision 3 · Separate HTTP load from background jobs

The [submission handler](../tms-application/src/main/java/et/tms/application/transcript/request/RequestTranscriptHandler.java) checks that the student exists, creates or retrieves a status, then offers only a new job to the queue. Replays return the stored status. The [controller](../tms-api/src/main/java/et/tms/api/transcripts/TranscriptsController.java) serves polling and download from that same store.

| Limit in the current process | What is limited | Saturation response |
| --- | --- | --- |
| [Token buckets](../tms-api/src/main/java/et/tms/api/ratelimit/ApiKeyTier.java) | Each API request consumes a token, including polls. Anonymous IPs start at 10 and refill 5 every 10 seconds. Recognized free keys use 30/+10 and paid keys 200/+100. | `429` with a calculated `Retry-After`. An unknown key uses the IP bucket. |
| [Submission gate](../tms-api/src/main/java/et/tms/api/ratelimit/ConcurrencyGate.java) | By default 5 transcript POSTs may run and 20 more may wait. The permit lasts through HTTP completion. | `429` with `Retry-After: 5`. Polls bypass this gate. |
| [Worker queue](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/BoundedTranscriptQueue.java) | Up to 100 waiting jobs. [One virtual thread](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/TranscriptWorker.java) simulates five seconds of work per job by default. | A rejected offer discards the new status and retry key, then returns `503` with `Retry-After: 5`. |

Five simultaneous submissions do not mean five simultaneous renders. If ten jobs arrive together at an idle worker, the last finishes in roughly 50 seconds at the simulated duration. The five-second retry hint tells the caller when to check again.

**Proposed durable workflow for R3.** Persist the authorized requester, scoped retry key, request fingerprint, selected revisions and queued status in one transaction. Return `202` after commit. A worker claims a queued row with an expiring lease, writes a protected document under the report ID and sets `READY` only after storage succeeds. Reclaim abandoned work using the same evidence. Retry the same input without creating a second job. Reject changed input under the same key. This removes the current gap between creating a visible status and offering the job.

## Verification by risk

| Test | Evidence to collect |
| --- | --- |
| Existing HTTP contracts | Run `mvn -pl tms-api -am test` from `tms/`. The [MockMvc suite](../tms-api/src/test/java/et/tms/api/TmsApiApplicationTests.java) checks schedule and poll URLs, separate reads, errors and versioned responses. |
| Proposed concurrency test | Use a disposable migrated PostgreSQL database, two independent connections and one remaining seat. Start both writes together. Assert exactly one committed ID and matching reads. Repeat against a capacity edit. |
| Proposed restart test | Stop a worker after it claims a job, restart and retry with the same key. Expect one report and one set of selected revisions. A different owner must be denied access. |
| Proposed authorization test | Use registrar, trainer, student and admin accounts. Check both the allowed record and an unrelated record for each read and mutation. |

[Continue to 09. API and UI Design →](api-ui-design.md)
