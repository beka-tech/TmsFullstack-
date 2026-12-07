# TMS Architecture and Developer Guide

TMS is a Spring Boot REST API for courses, students, enrollments, and registrar reports. The project uses a Maven parent with four modules. `tms-api` is the runnable application; the other modules produce library JARs.

The Infrastructure package layout was updated on **2026-12-05**. The verification findings in section 9 are historical results from **2026-11-30**.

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
|       |-- enrollment/              Enrollment handler, commands, responses, and ports
|       `-- report/                  Registrar and student projections
|
|-- tms-infrastructure/
|   |-- pom.xml
|   |-- src/main/java/et/tms/infrastructure/
|   |   |-- repository/              Spring Data repositories and JPQL DTO projections
|   |   |-- adapter/                 Application port implementations backed by JPA
|   |   |-- service/                 Course and enrollment services
|   |   `-- seeder/                  Development data seeders
|   `-- src/main/resources/db/migration/  Flyway migrations V1 through V9
|
`-- tms-api/
    |-- pom.xml                      Spring Boot executable packaging
    |-- src/main/java/et/tms/api/
    |   |-- TmsApiApplication.java   Application entry point
    |   |-- course/                 Course controllers, assembler, HTTP links
    |   |-- controller/             Student, admin, and registrar controllers
    |   |-- service/                Retained student and registrar services
    |   |-- dto/, exception/        Retained student DTOs and exception
    |   |-- report/                 Retained enrollment report service
    |   |-- enrollment/             Legacy in-memory enrollment examples
    |   |-- assessment/             Assessment result placeholder
    |   |-- error/                  ProblemDetail handling and diagnostics
    |   |-- web/                    Audit interceptor and MVC configuration
    |   |-- config/                 Security, logging, auditing, properties
    |   `-- test/                   Demonstration endpoints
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
| `tms-application` | Course listing and enrollment handlers, application and persistence ports, commands, requests, responses, pagination, report projections, application exceptions | `tms-domain` |
| `tms-infrastructure` | Course and enrollment services, direct port implementations, Spring Data repositories and adapters, seeders, database migrations | `tms-application`, `tms-domain` |
| `tms-api` | HTTP endpoints, validation entry points, error translation, configuration, application startup | All three library modules |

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

Infrastructure is packaged by technical type: `repository`, `adapter`, `service`, and `seeder`. `CourseService` directly implements the Application-owned `CourseCatalog` port, and `JpaEnrollmentRegistry` directly implements `EnrollmentRegistry`. These implementations call Spring Data repositories in Infrastructure. `CourseEnrollmentService` also lives in Infrastructure and calls those repositories directly. Application owns the port contracts and DTOs; retained JPA repository adapters implement the older course and student repository contracts. Services retain Spring annotations for component registration and transaction boundaries, while Spring Data paging and JPQL queries stay in Infrastructure. Domain entities use JPA, Hibernate, and Spring Data auditing, so the domain module retains persistence framework dependencies.

### Main classes

| Package | Classes and purpose |
| --- | --- |
| `application.common` | `PagedRequest`, `PagedResponse`, `ApplicationException`, `NotFoundException`, `ConflictException` |
| `application.course` | Shared `CourseResponse` used by course queries and endpoints |
| `application.course.list` | `ListCoursesHandler`, `ListCoursesQuery` |
| `application.course.create` | `CreateCourseRequest` |
| `application.course.update` | `UpdateCourseRequest` |
| `application.course.enrollment` | `EnrollStudentRequest`, `EnrollmentResponse` for course-scoped enrollment endpoints |
| `application.course.port` | Retained persistence contracts: `CourseRepository`, `StudentRepository`, `EnrollmentRepository`, `EnrollmentCounter` |
| `application.enrollment.enroll` | `EnrollStudentCommand`, `EnrollStudentHandler`, `EnrollmentCreated` |
| `application.enrollment.schedule` | `GetStudentScheduleQuery`, `GetStudentScheduleHandler`, `ScheduleDto`, `ScheduleItemDto` |
| `application.enrollment.port` | `CourseCatalog`, `EnrollmentRegistry`: application ports implemented directly in Infrastructure |
| `application.report` | `CourseEnrollmentCount`, `CourseAverageGpa`, `StudentSummary`, `StudentEnrollmentCount` |
| `infrastructure.repository` | Spring Data `CourseRepository`, `EnrollmentRepository`, `StudentRepository`; JPQL DTO projection queries |
| `infrastructure.adapter` | `JpaEnrollmentRegistry`, `JpaCourseRepositoryAdapter`, `JpaStudentRepositoryAdapter` |
| `infrastructure.service` | `CourseService`, `CourseEnrollmentService` |
| `infrastructure.seeder` | `DevDataSeeder`, `CatalogSeeder` |
| `api.course` | `CourseController`, `CourseEnrollmentController`, `CourseAssembler`, `CourseDetail`, `LinkDto` |

### Current separation boundaries

Course CRUD and search follow `CourseController` -> Infrastructure `CourseService` -> Spring Data repositories. Enrollment requests follow `CourseEnrollmentController` -> Infrastructure `CourseEnrollmentService` -> Spring Data repositories. `CourseService` translates Application paging requests into Spring Data sorting and pagination and converts projected results to `PagedResponse`. The Application `EnrollStudentHandler` depends on `CourseCatalog` and `EnrollmentRegistry`; their implementations remain in Infrastructure. Course lookup belongs to `CourseCatalog`, while `EnrollmentRegistry` owns student existence, duplicate enrollment checks, enrollment creation, and schedules. The older application repository interfaces and their course/student adapters remain available independently of these direct service dependencies. Older student and registrar features still have services inside the API module, and `RegistrarController` directly uses repositories. The legacy `/api/enrollments` endpoint uses a separate in-memory store; it does not persist records through `CourseEnrollmentService`.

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
POST /api/courses/{courseId}/enrollments
    -> security filters and request logging
    -> MVC audit interceptor
    -> CourseEnrollmentController validates EnrollStudentRequest
    -> Infrastructure CourseEnrollmentService opens a transaction
    -> Spring Data repositories load the course/student
    -> CourseEnrollmentService checks duplicate and capacity rules
    -> the enrollment repository persists Enrollment through Spring Data
    -> EnrollmentResponse is returned with HTTP 201 and a Location header
```

Repositories use JPQL constructor projections into the shared `et.tms.application.course.CourseResponse`, course-scoped `et.tms.application.course.enrollment.EnrollmentResponse`, schedule `et.tms.application.enrollment.schedule.ScheduleItemDto`, and report DTOs under `et.tms.application.report`. Course controllers return response DTOs rather than serializing JPA entities.

`ApiExceptionHandler` translates application not-found errors to `404`, conflicts and student optimistic locking errors to `409`, and request validation errors to `400`. It also handles the diagnostic database exception as `503` and unexpected exceptions as `500`, using `ProblemDetail` responses.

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

## 6. Main HTTP endpoints

The table describes the controller implementations. Some OpenAPI annotations still need alignment with their actual responses.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/api/courses` | Search, sort, and paginate courses |
| POST | `/api/courses` | Create a course; returns `201` and `Location` |
| GET | `/api/courses/{id}` | Get course details and action links |
| PUT | `/api/courses/{id}` | Update title and capacity; returns `204` |
| DELETE | `/api/courses/{id}` | Delete a course without dependent records; returns `204` |
| GET | `/api/courses/{courseId}/enrollments` | List persistent enrollments for a course |
| POST | `/api/courses/{courseId}/enrollments` | Enroll an existing student; returns `201` and `Location` |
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

Persistent enrollment requests contain a positive student ID:

```json
{
  "studentId": 1
}
```

Course listing accepts `page`, `pageSize`, `search`, `orderBy`, and `descending`. Pages start at 1; the default page size is 20 and the maximum is 50. Sorting supports `title`, `code`, and `maxCapacity`, with ID as a tie-breaker. Responses contain `items`, `totalCount`, `page`, `pageSize`, `totalPages`, `hasPrevious`, and `hasNext`.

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

[SecurityConfig.java](tms-api/src/main/java/et/tms/api/config/SecurityConfig.java) currently permits documentation and most `/api/**` requests. Assessment endpoints require authentication. Sessions are stateless and CSRF is disabled.

`TrainingAuthFilter` treats any nonblank `X-Training-User` header as authenticated and assigns no roles. It is a training authentication mechanism. `AdminStudentController` declares `@PreAuthorize("hasRole('ADMIN')")`, but method security is not enabled, so that annotation currently does not restrict access.

`RequestLoggingFilter` accepts a valid `X-Correlation-Id` or generates one, adds it to the response and logging context, and records request status and duration. `AuditLogInterceptor`, registered through `WebConfig`, logs API calls and responses.

## 9. Verification and remaining work

Verification on **2026-12-05** completed `mvn -B -ntp clean test` successfully across all four modules. All **13 integration tests passed**, including course lookup through `CourseCatalog` with enrollment counts for populated and empty courses and an empty result for a missing code. The clean build verifies repository discovery under the new package layout.

Historical verification on **2026-11-30** completed `mvn -B -pl tms-api -am clean verify` successfully. All **12 integration tests passed** at that time. The executable JAR contained the three internal module JARs, with `CourseService` and `CourseEnrollmentService` then in the application JAR and all nine migration files in the infrastructure JAR. These results predate the Infrastructure package reorganization and do not verify the current layout.

The tests cover component discovery, repository projections, course CRUD/search, deterministic sorting across pages, course update and enrollment commits without a caller transaction, enrollment retrieval/listing scoped to a course, sequential capacity checks, missing resources, capacity reduction, and request validation. Because tests use Hibernate-generated H2 tables with Flyway disabled, PostgreSQL migrations and their migration-defined unique/check constraints remain unverified by this suite.

The following behavior was observed in the review and remains follow-up work:

| Area | Current behavior | Relevant source |
| --- | --- | --- |
| Admin access | Anonymous requests to the deleted-student endpoint return `200` | [SecurityConfig](tms-api/src/main/java/et/tms/api/config/SecurityConfig.java) |
| Concurrent enrollment | Five concurrent enrollments succeeded in a course with one seat | [CourseEnrollmentService](tms-infrastructure/src/main/java/et/tms/infrastructure/service/CourseEnrollmentService.java) |
| Course links | `href`, `rel`, and `method` contain values in the wrong order | [CourseAssembler](tms-api/src/main/java/et/tms/api/course/CourseAssembler.java) |
| Course deletion | Deleting an enrolled course returns `500` when the database rejects it | [CourseService](tms-infrastructure/src/main/java/et/tms/infrastructure/service/CourseService.java) |
| Top courses | The requested five-row limit is created but never passed to the query | [RegistrarService](tms-api/src/main/java/et/tms/api/service/RegistrarService.java) |
| Legacy enrollment lookup | Following the creation response's `Location` returns `405` because no GET-by-ID route exists | [EnrollmentController](tms-api/src/main/java/et/tms/api/enrollment/EnrollmentController.java) |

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
