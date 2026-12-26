# TMS Architecture and Developer Guide

TMS is a Spring Boot REST API for courses, students, enrollments, registrar reports and a transcript processing demo. The project uses a Maven parent with four modules. `tms-api` is the runnable application. The other modules produce library JARs.

The [TMS project design, stages 02–09](docs/roadmap.md) follows a learner from registration to a verifiable record. See [TMS business use cases](docs/tms-use-cases.md) for current coverage and [API and UI design](docs/api-ui-design.md) for request examples and the proposed registrar workflow.

## 1. Project layout

Run Maven commands from `tms/`, the directory containing the parent [pom.xml](pom.xml). The current Git repository root is one directory above it, at `TmsFullstack/`.

```text
tms/
|-- pom.xml                          Parent POM and four-module reactor
|-- mvnw, mvnw.cmd, .mvn/             Maven wrapper
|-- ReadMe.md                        Quick commands
|-- Docs.md                          Architecture and developer guide
|
|-- tms-domain/
|   |-- pom.xml
|   `-- src/main/java/et/tms/domain/entity/
|       |-- Course.java
|       |-- Student.java
|       |-- Enrollment.java
|       |-- Assessment.java
|       `-- Certificate.java
|
|-- tms-application/
|   |-- pom.xml
|   `-- src/main/java/et/tms/application/
|       |-- common/                  Pagination and application exceptions
|       |-- course/                  Course use-case slices, shared response, retained ports
|       |-- enrollment/              Enrollment commands, queries, handlers, and ports
|       |-- pipeline/                Handler logging and validation
|       |-- report/                  Registrar query contract and report projections
|       |-- student/                 Student use-case contract and result
|       `-- transcript/              Job states, request handler, queue and status ports
|
|-- tms-infrastructure/
|   |-- pom.xml
|   |-- src/main/java/et/tms/infrastructure/
|   |   |-- repository/              Spring Data repositories and JPQL DTO projections
|   |   |-- adapter/                 Application port implementations backed by JPA
|   |   |-- persistence/             Course-scoped enrollment queries
|   |   |-- service/                 JPA implementations for student and registrar
|   |   |-- seeder/                  Development data seeders
|   |   |-- caching/                 Course cache, keys and metrics
|   |   `-- transcripts/             In-memory status store, queue and worker
|   `-- src/main/resources/db/migration/  Flyway migrations V1 through V9
|
`-- tms-api/
    |-- pom.xml                      Spring Boot executable packaging
    |-- src/main/java/et/tms/api/
    |   |-- TmsApiApplication.java   Application entry point
    |   |-- course/                 Course CRUD and course-scoped enrollment reads
    |   |   |-- v1/                 Deprecated flat course listing
    |   |   `-- v2/                 Course listing envelope and pagination links
    |   |-- enrollment/
    |   |   |-- v2/                 Enrollment request, command mapping, student schedule
    |   |   `-- legacy/             Unversioned in-memory enrollment endpoints
    |   |-- student/                Student and admin endpoints with their HTTP DTOs
    |   |-- registrar/              Registrar reports
    |   |-- assessment/             Assessment result placeholder
    |   |-- transcripts/            v2 request, status and sample download
    |   |-- ratelimit/              Client quotas and transcript submission limits
    |   |-- error/                  Shared ProblemDetail translation
    |   |-- web/                    MVC configuration, version headers, request logging
    |   |-- security/               Security filter chain and training authentication
    |   |-- docs/                   OpenAPI groups for legacy, v1, and v2
    |   |-- config/                 Boot properties and JPA auditing
    |   `-- demo/                   Diagnostics, sample queries, and worker smoke check
    |-- src/main/resources/
    |   |-- application.yml
    |   `-- application-prod.yml
    `-- src/test/
        |-- java/et/tms/api/TmsApiApplicationTests.java
        `-- resources/application-test.properties
```

## 2. Module responsibilities and dependencies

| Module | Owns | Internal dependencies |
| --- | --- | --- |
| `tms-domain` | JPA entities and their relationships | None |
| `tms-application` | Use cases, CQRS handlers, application and persistence ports, projections, validation, and course CRUD transaction boundaries | `tms-domain` |
| `tms-infrastructure` | JPA implementations, Spring Data queries and sorting, enrollment persistence, seeders, and Flyway migrations | `tms-application`, `tms-domain` |
| `tms-api` | HTTP routes, request binding, versioned responses, error translation, security, and composition | All three library modules |

Arrows below mean "depends on":

```mermaid
flowchart TD
    API["tms-api"] --> Infrastructure["tms-infrastructure"]
    API --> Application["tms-application"]
    API --> Domain["tms-domain"]
    Infrastructure --> Application
    Infrastructure --> Domain
    Application --> Domain
```

The parent POM centralizes Java and internal module versions. Every child inherits `et.tms:tms-parent:1.0.0`. Only the API POM declares `spring-boot-maven-plugin`; the library modules remain ordinary JARs.

The API is organized by feature. Keep a controller and its HTTP records or link builder together. Add a version subpackage when a feature has multiple public contracts. The runnable API assembles the other modules. The course, enrollment, student, and registrar controllers call services or interfaces. The teaching examples in `api.demo` still use JPA and Spring Data directly.

| Flow | Service or handler | Persistence boundary |
| --- | --- | --- |
| Unversioned, v1, and v2 course listing | `ListCoursesHandler` | `CachedCourses` loads misses through `CourseService` and the JPA course adapter |
| Course CRUD and course-scoped enrollment reads | `CourseService` and `CourseEnrollmentService` | Course operations use JPA adapters. Roster reads call Spring Data repositories directly. |
| v2 enrollment and student schedule | `EnrollStudentHandler` and `GetStudentScheduleHandler` | `CourseCatalog` and `EnrollmentRegistry` |
| Student details, updating, and soft deletion | `StudentUseCases` | `JpaStudentUseCases` |
| Registrar reports | `RegistrarQueries` | `JpaRegistrarQueries` |
| Transcript requests | `RequestTranscriptHandler` | `EnrollmentRegistry` checks the student. The job and status live in memory. |

The existing student and registrar listings expose Spring Data `Page` and `Slice` JSON. Their application interfaces retain those return types for compatibility. Course listing uses `PagedResponse`, which the v2 controller maps to its own envelope. The legacy in-memory enrollment routes retain a separate store.

### Adding or changing an endpoint

1. Put the controller under its feature package in `tms-api`. Keep path variables, query parameters, HTTP status, headers, and links there. For a version-specific request, map its HTTP record to an application command, as `EnrollmentsController` does.
2. Reuse the applicable use case. For a new CQRS use case, put the command or query, handler, and result together in `tms-application`. Put rules and write transaction boundaries with the use case.
3. Define the persistence operations the use case needs through application-owned ports. Implement them in `tms-infrastructure`, which owns JPA queries, projections, and migrations. Keep the network response free of JPA entities and lazy associations.
4. Use Bean Validation for request constraints. The CQRS pipeline validates application requests before executing handlers, including calls from outside MVC. Map application failures to HTTP with shared advice or with feature-specific mapping for result types.
5. Verify the route, status, response fields, and errors in MockMvc. For versioned endpoints, verify the generated OpenAPI path and update its package group if the feature is new to that version. Follow the [API versioning policy](docs/api-versioning-policy.md) when changing a published contract.

## 3. Startup and request flow

[TmsApiApplication.java](tms-api/src/main/java/et/tms/api/TmsApiApplication.java) explicitly configures discovery across modules:

```java
@SpringBootApplication(scanBasePackages = "et.tms")
@ConfigurationPropertiesScan
@EntityScan(basePackages = "et.tms.domain")
@EnableJpaRepositories(basePackages = "et.tms.infrastructure.repository")
```

- Component scanning discovers API components, Application course and enrollment handlers, Infrastructure adapters/services, and seeders.
- Entity scanning discovers the domain entities.
- Repository scanning discovers the infrastructure repositories.
- Configuration property scanning discovers `PaymentProperties` under the API package.
- `JpaAuditingConfig` enables auditing for student modification timestamps.

A course enrollment request follows this path:

```text
POST /api/v2/enrollments
    -> security filters and request logging
    -> MVC audit interceptor
    -> EnrollmentsController maps the request to EnrollStudentCommand
    -> the validation aspect validates the command
    -> EnrollStudentHandler checks course and student existence, duplicates, and capacity
    -> JpaEnrollmentRegistry persists Enrollment in a transaction
    -> EnrollmentCreated is returned with HTTP 201 and a Location header for the student schedule
```

Repositories use JPQL constructor projections into the shared `et.tms.application.course.CourseResponse`, course-scoped `et.tms.application.course.enrollment.EnrollmentResponse`, schedule `et.tms.application.enrollment.schedule.ScheduleItemDto`, and report DTOs under `et.tms.application.report`. Course controllers return response DTOs rather than serializing JPA entities.

`ApiExceptionHandler` translates application not-found errors to `404`, conflicts and student optimistic locking errors to `409`, and MVC or CQRS request validation errors to `400` with field errors. It also handles the diagnostic database exception as `503` and unexpected exceptions as `500`, using `ProblemDetail` responses.

## 4. Prerequisites and local configuration

- JDK **25**, matching the parent POM.
- Maven available as `mvn`, or the repository wrapper, which targets Maven **3.10.0**.
- A running PostgreSQL instance and an existing database for normal application startup.

The build uses Spring Boot **4.1.2**. Shared settings are in [application.yml](tms-api/src/main/resources/application.yml).

| Environment variable | Purpose | Configured default |
| --- | --- | --- |
| `TMS_DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/tms` |
| `TMS_DB_USERNAME` | Database user | `postgres` |
| `TMS_DB_PASSWORD` | Database password | Local development fallback in `application.yml` |
| `TMS_PAYMENTS_GATEWAY_URL` | Payment gateway configuration value | `https://pay.example.et/api` |

Set credentials for your own database. Example in PowerShell:

```powershell
$env:TMS_DB_URL = 'jdbc:postgresql://localhost:5432/tms'
$env:TMS_DB_USERNAME = 'postgres'
$env:TMS_DB_PASSWORD = '<your-local-password>'
```

Flyway applies the SQL migrations during normal startup. Hibernate uses `ddl-auto: validate` to check entity/schema alignment. Open Session in View is disabled.

## 5. Build, test, and run

All commands below run from the `tms/` directory. The installed `mvn` command was used for the verified build.

### Build the executable application and run tests

```powershell
mvn -B -pl tms-api -am clean verify
```

`-pl tms-api` selects the runnable module. `-am` also builds its required sibling modules. The resulting executable is `tms-api/target/tms-api-1.0.0.jar`.

### Run the packaged application

Configure PostgreSQL first, then run:

```powershell
java -jar .\tms-api\target\tms-api-1.0.0.jar
```

### Run during development with Maven

Install sibling artifacts before running the API module by itself:

```powershell
mvn -B clean install
mvn -pl tms-api spring-boot:run
```

Use `-am` for reactor build goals such as `verify` or `install`. Invoke `spring-boot:run` only on `tms-api` because the parent and library modules have no application entry point.

### Useful commands

```powershell
# Run tests across the API and its dependencies
mvn -B -pl tms-api -am test

# Compile the domain module
mvn -B -pl tms-domain -am compile
```

Wrapper equivalents use `.\mvnw.cmd` on Windows and `./mvnw` on macOS/Linux in place of `mvn`. The Windows wrapper failed locally during review with `Cannot index into a null array`; installed Maven completed the build successfully.

With the default server port, the configured documentation routes are:

- Scalar UI: <http://localhost:8080/docs>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Grouped OpenAPI documents: `/v3/api-docs/unversioned`, `/v3/api-docs/v1`, and `/v3/api-docs/v2`

## 6. Main HTTP endpoints

The table describes the controller implementations. Some OpenAPI annotations still need alignment with their actual responses.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/api/courses` | Search, sort, and paginate courses |
| GET | `/api/v1/courses` | Deprecated flat course page with `items` and paging fields at the root |
| GET | `/api/v2/courses` | Course page with `data`, `meta`, and `links` |
| POST | `/api/v2/enrollments` | Enroll by student ID and course code, then return `201` with the schedule URL |
| GET | `/api/v2/enrollments/{studentId}/schedule` | Retrieve a student's course schedule |
| POST | `/api/v2/transcripts` | Submit a transcript job and return `202` with the polling URL |
| GET | `/api/v2/transcripts/{id}/status` | Read the current job state |
| GET | `/api/v2/transcripts/{id}/download` | Download sample text for a ready job |
| POST | `/api/courses` | Create a course; returns `201` and `Location` |
| GET | `/api/courses/{id}` | Get course details and action links |
| PUT | `/api/courses/{id}` | Update title and capacity; returns `204` |
| DELETE | `/api/courses/{id}` | Delete a course without dependent records; returns `204` |
| GET | `/api/courses/{courseId}/enrollments` | List persistent enrollments for a course |
| GET | `/api/courses/{courseId}/enrollments/{id}` | Get an enrollment within its course |
| GET | `/api/students` | List students using one-based pagination |
| GET / PUT / DELETE | `/api/students/{id}` | Read, update with version checking, or soft-delete a student |
| GET | `/api/admin/students/deleted` | List soft-deleted students; see the security behavior below |
| GET | `/api/registrar/courses/enrollment-counts` | Report course enrollment counts |
| GET | `/api/registrar/courses/average-gpa` | Report average student GPA by course |
| GET | `/api/registrar/courses/top` | Return popularity-ordered courses; currently has no five-row limit |
| GET | `/api/assessments/results` | Return placeholder assessment data; requires authentication |
| GET / POST | `/api/enrollments` | List or create legacy in-memory enrollment records |
| DELETE | `/api/enrollments/{id}` | Delete a legacy in-memory enrollment |

Additional registrar student reports, worker smoke checks, and demonstration endpoints are defined in the API controllers. `GET /api/error` deliberately throws a simulated database exception.

### Course requests and pagination

Course creation accepts:

```json
{
  "code": "TST-999",
  "title": "Example course",
  "maxCapacity": 20
}
```

Codes use 2-4 uppercase letters, a hyphen, and three digits. Titles are required and limited to 200 characters. Capacity must be between 1 and 200. Course updates accept `title` and `maxCapacity`.

Use `POST /api/v2/enrollments` to enroll a student. The v2 request contains a positive student ID and a course code. The course-scoped collection and detail endpoints serve GET requests.

```json
{
  "studentId": 1,
  "courseCode": "CS-101"
}
```

Course listing accepts `page`, `pageSize`, `search`, `orderBy`, and `descending`. Pages start at 1; the default page size is 20 and the maximum is 50. Sorting supports `title`, `code`, and `maxCapacity`, with ID as a tie-breaker. Unversioned and v1 responses contain `items`, `totalCount`, `page`, `pageSize`, `totalPages`, `hasPrevious`, and `hasNext`. In v2, rows appear under `data`, paging fields under `meta`, and navigation under `links`.

## 7. Database migrations and profiles

Migrations live in [tms-infrastructure/src/main/resources/db/migration](tms-infrastructure/src/main/resources/db/migration) because database schema management belongs to Infrastructure. Maven packages the scripts in the infrastructure JAR, which `tms-api` includes in its executable application. Flyway discovers them at its default `classpath:db/migration` location. Runtime configuration stays in `tms-api/src/main/resources/application.yml` and `application-prod.yml`.

| Version | Change |
| --- | --- |
| V1 | Create students, courses, and enrollments |
| V2 | Add assessments and certificates |
| V3 | Add natural-key uniqueness and value constraints |
| V4 | Make enrollment foreign-key delete restrictions explicit |
| V5 | Add enrollment archival flag |
| V6 | Remove enrollment archival flag |
| V7 | Add student modification timestamp and optimistic-lock version |
| V8 | Add student soft deletion |
| V9 | Rename course capacity column and its check constraint |

Add a new versioned migration for subsequent schema changes. Preserve migrations that have already been applied to existing databases.

### Development seed data

Both seeders use `@Profile("!prod")`, so they also run during tests. `DevDataSeeder` runs first; `CatalogSeeder` runs second. On a fresh database, they produce **5 students, 4 enrollments, and 25 courses**.

`DevDataSeeder` skips its work when the visible student count is greater than zero. `CatalogSeeder` adds missing catalog codes. These checks do not guarantee recovery from every partially populated database state.

### Production profile

Activate `prod` when running the packaged application:

```powershell
java -jar .\tms-api\target\tms-api-1.0.0.jar --spring.profiles.active=prod
```

This profile excludes development seeders. The current `application-prod.yml` contains only comments, so shared documentation, SQL logging, database defaults, and security settings still apply unless explicitly overridden.

### Test profile

[application-test.properties](tms-api/src/test/resources/application-test.properties) configures H2 in PostgreSQL compatibility mode, disables Flyway, and uses Hibernate `create-drop`. H2 and these settings are available on the test classpath; the packaged application does not include this H2 test setup.

## 8. Security and observability

[SecurityConfig.java](tms-api/src/main/java/et/tms/api/security/SecurityConfig.java) currently permits documentation and most `/api/**` requests. Assessment endpoints require authentication. Sessions are stateless and CSRF is disabled.

`TrainingAuthFilter` treats any nonblank `X-Training-User` header as authenticated and assigns no roles. It is a training authentication mechanism. `AdminStudentController` declares `@PreAuthorize("hasRole('ADMIN')")`, but method security is not enabled, so that annotation currently does not restrict access.

`RequestLoggingFilter` accepts a valid `X-Correlation-Id` or generates one, adds it to the response and logging context, and records request status and duration. Application handler logs reuse that correlation ID. `AuditLogInterceptor`, registered through `WebConfig`, logs API calls and responses.

## 9. Verification and remaining work

Verification on **2026-12-09** completed `mvn -B -ntp -pl tms-api -am clean verify` with **21 integration tests passing** and built the executable API JAR. Coverage includes versioned course listings, v2 enrollment and schedule retrieval, field validation problems, generated OpenAPI paths, and the student and registrar response contracts.

Verification on **2026-12-05** completed `mvn -B -ntp clean test` successfully across all four modules. All **13 integration tests passed**, including course lookup through `CourseCatalog` with enrollment counts for populated and empty courses and an empty result for a missing code. The clean build verifies repository discovery under the new package layout.

Historical verification on **2026-11-30** completed `mvn -B -pl tms-api -am clean verify` successfully. All **12 integration tests passed** at that time. The executable JAR contained the three internal module JARs, with `CourseService` and `CourseEnrollmentService` then in the application JAR and all nine migration files in the infrastructure JAR. These results predate the Infrastructure package reorganization and do not verify the current layout.

The tests cover component discovery, repository projections, course CRUD/search, deterministic sorting across pages, course update and enrollment commits without a caller transaction, enrollment retrieval/listing scoped to a course, rejection of the retired course-scoped POST, sequential capacity checks, missing resources, capacity reduction, and request validation. Because tests use Hibernate-generated H2 tables with Flyway disabled, PostgreSQL migrations and their migration-defined unique/check constraints remain unverified by this suite.

The following behavior was observed in the review and remains follow-up work:

| Area | Current behavior | Relevant source |
| --- | --- | --- |
| Admin access | Anonymous requests to the deleted-student endpoint return `200` | [SecurityConfig](tms-api/src/main/java/et/tms/api/security/SecurityConfig.java) |
| Concurrent enrollment | The v2 handler checks available capacity before the registry's write transaction. The retired course-scoped POST previously accepted five concurrent enrollments for one seat. | [EnrollStudentHandler](tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentHandler.java) |
| Course links | `href`, `rel`, and `method` contain values in the wrong order | [CourseAssembler](tms-api/src/main/java/et/tms/api/course/CourseAssembler.java) |
| Course deletion | Deleting an enrolled course returns `500` when the database rejects it | [CourseService](tms-application/src/main/java/et/tms/application/course/CourseService.java) |
| Top courses | The endpoint returns the full popularity-ordered report. Confirm the intended limit and consumer expectations before changing it. | [RegistrarController](tms-api/src/main/java/et/tms/api/registrar/RegistrarController.java) |
| Legacy enrollment lookup | Following the creation response's `Location` returns `405` because no GET-by-ID route exists | [EnrollmentController](tms-api/src/main/java/et/tms/api/enrollment/legacy/EnrollmentController.java) |

Recommended follow-up order:

1. Before production use, configure real authentication and admin authorization. Limit teaching endpoints to development profiles and verify profile-specific access with integration tests.
2. Serialize last-seat allocation against capacity updates, and test concurrent requests and Flyway migrations on PostgreSQL.
3. Align the published v1 lifecycle with the configured dates. The versioning policy names January 1, 2027 as the earliest sunset under its release assumption. MVC currently emits December 13, 2026. [Versioning policy](docs/api-versioning-policy.md) · [WebConfig](tms-api/src/main/java/et/tms/api/web/WebConfig.java)

An additional cleanup is the unused `existsById(String)` overload in [CourseRepository](tms-infrastructure/src/main/java/et/tms/infrastructure/repository/CourseRepository.java); course IDs use `Long`.

## 10. Git workflow: commit and push changes

The examples below use the current branch, `Clean-Architecture`, and its remote, `origin`:

```text
https://github.com/beka-tech/TmsFullstack-.git
```

Git commands in this section run from **`TmsFullstack/`**, the Git repository root. From that directory, this guide's path is **`tms/Docs.md`**. Maven commands elsewhere in this guide run from the nested `tms/` build directory.

### Step 1: Confirm the repository and branch

```powershell
Set-Location 'C:\Users\abeka\Desktop\TmsFullstack'
git status --short --branch
git branch --show-current
git remote -v
```

For this documentation update, the branch should be `Clean-Architecture`. If you need to switch to it, do so before staging:

```powershell
git switch Clean-Architecture
```

### Step 2: Stage and review the documentation

```powershell
git add -- tms/Docs.md
git diff --cached --check
git diff --cached --stat
git diff --cached
```

Review the entire staged diff. A commit includes every staged file, including any files staged before these commands. A new, untracked file appears in the staged diff after `git add`.

For future Java, POM, or migration changes, run the reactor checks before committing. From the Git repository root, use:

```powershell
mvn -B -f .\tms\pom.xml -pl tms-api -am clean verify
```

Stage additional changes by their specific paths after reviewing them. Generated `target/` contents are ignored by the project's `.gitignore`.

### Step 3: Commit the reviewed changes

```powershell
git commit -m "docs: add TMS architecture and Git workflow"
git status --short --branch
```

Before the next step, ensure there are no remaining uncommitted changes. Preserve any remaining work in a separate appropriate commit or stash before rebasing.

### Step 4: Synchronize with the remote branch

```powershell
git fetch origin
git rebase origin/Clean-Architecture
```

Fetching refreshes the remote branch information. Rebasing places your new local commits after the current remote commits.

If Git reports conflicts, edit the conflicted files, stage each resolved file with `git add -- path/to/file`, and run:

```powershell
git rebase --continue
```

To cancel the rebase and return to its starting state, use `git rebase --abort`.

### Step 5: Push and verify

```powershell
git push origin Clean-Architecture
git status --short --branch
git log -1 --oneline
```

A successful push publishes the local commits to `origin/Clean-Architecture`. The status should show a clean working tree with no commits ahead of or behind its upstream branch. Confirm the latest commit on the repository's `Clean-Architecture` branch in GitHub.

If the push is rejected because the remote branch advanced, repeat the fetch, rebase, and push steps. If GitHub requires a pull request, push the commit to a new branch and open a pull request targeting `Clean-Architecture`:

```powershell
git switch -c docs/tms-architecture-guide
git push -u origin docs/tms-architecture-guide
```
