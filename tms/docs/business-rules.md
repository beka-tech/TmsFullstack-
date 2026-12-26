# 05. Business Rules

[04. Use Case Design](tms-use-cases.md) · [06. Domain Modeling](domain-model.md)

Meron (student 42) takes the last seat in `JAVA-101`. Her browser times out and she submits the request again. Should TMS say the class is full? **Return `already_enrolled` to Meron and `course_full` to the next new learner.** A registrar can confirm Meron's place on the roster without creating a second booking.

The first four sections describe the current code and migrated PostgreSQL schema. Rules beginning with `BR-P` are proposals for the training center. The example IDs are illustrative.

## Booking decisions in order · UC-11 to UC-13

Apply the first matching row to `POST /api/v2/enrollments`. The unversioned in-memory enrollment demo has separate data.

| Rule | Condition | Decision |
| --- | --- | --- |
| BR-EN-01 | Student ID is below 1, or the code fails the pattern `^[A-Z]{2,4}-[0-9]{3}$` | `400` with field errors. `JAVA-101` passes, `java-101` fails. |
| BR-EN-02 | No course matches the exact code | `404 course_not_found`, even when the student is also unknown. |
| BR-EN-03 | The student lookup finds no visible row | `404 student_not_found`. A soft-deleted student is hidden. A visible student with `active=false` passes this check. |
| BR-EN-04 | This student already has an enrollment for this course | `409 already_enrolled`, even at 20/20. PostgreSQL also enforces the unique pair. |
| BR-EN-05 | The enrollment count is at least the course capacity | `409 course_full`. Every enrollment row counts, including one with a null grade. |
| BR-EN-06 | The checks pass and the write succeeds | Persist one enrollment with a timestamp and a null grade. Invalidate the course cache. Return `201` with the enrollment ID and a `Location` pointing to the student's schedule. |

The error names above are the final segment of the response's `type` URI. See the [command constraints](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentCommand.java), [decision order](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentHandler.java) and [HTTP mapping](../tms-api/src/main/java/et/tms/api/enrollment/v2/EnrollmentsController.java).

**Concurrency gap.** The [catalog lookup](../tms-application/src/main/java/et/tms/application/course/CourseService.java) and [enrollment insert](../tms-infrastructure/src/main/java/et/tms/infrastructure/adapter/JpaEnrollmentRegistry.java) run in separate transactions in the normal HTTP flow. At 19/20, Meron and Dawit can both read 19 and insert different pairs. The unique constraint permits both. Even two simultaneous requests for the same pair can reach the database constraint without receiving the normal duplicate response. BR-P-03 defines the required fix.

## Student and course records · UC-02 to UC-07, UC-15

| Rule | Current decision | Boundary check |
| --- | --- | --- |
| BR-ST-01 | The database requires a unique registration number up to 20 characters, a name up to 100 characters and GPA from 0 through 4. | An archived record still reserves its number. The API has no student registration operation yet. |
| BR-ST-02 | A student edit requires a nonblank name, GPA in range and the version read by the editor. | `4.00` passes, `4.01` returns `400`. After an edit advances version 3 to 4, another update using 3 returns `409`. Reload before merging changes. |
| BR-ST-03 | Archiving sets `deleted=true` and hides the student from ordinary student queries. The admin query reads deleted rows. | Archiving leaves enrollment rows in place. No seat is released. The service does not check for current bookings. |
| BR-CO-01 | Creation requires a unique code matching BR-EN-01 and a nonblank title of at most 200 characters. Updates change title and capacity only. | A repeated code returns `409`. Two distinct codes may share a title. |
| BR-CO-02 | The API accepts capacities 1–200. An edit must accommodate every existing enrollment. PostgreSQL checks only that capacity is positive. | At 19 bookings, 19 is valid, 18 returns `409`, and 201 returns `400`. |
| BR-CO-03 | Foreign keys prevent deleting a course that still has enrollments, assessments or certificates. | The service attempts physical deletion. The [exception handler](../tms-api/src/main/java/et/tms/api/error/ApiExceptionHandler.java) has no dedicated conflict mapping for this database failure. |

See [student input](../tms-api/src/main/java/et/tms/api/student/UpdateStudentRequest.java), [student writes](../tms-infrastructure/src/main/java/et/tms/infrastructure/service/JpaStudentUseCases.java), [student visibility](../tms-domain/src/main/java/et/tms/domain/entity/Student.java), [course input](../tms-application/src/main/java/et/tms/application/course/create/CreateCourseRequest.java), [course writes](../tms-application/src/main/java/et/tms/application/course/CourseService.java) and [Flyway migrations](../tms-infrastructure/src/main/resources/db/migration/).

## Interpreting registrar reports · UC-31, UC-32, UC-34

| Rule | Report under `/api/registrar` | Who counts |
| --- | --- | --- |
| BR-RP-01 | `students/active-count` | Visible active students with GPA **at least** `minimumGpa` (default 3.0). An active 3.00 counts. An inactive 4.00 and an active 2.99 do not. |
| BR-RP-02 | `students/without-enrollments/subquery` and `…/left-join` | Both return names of visible students with zero enrollments, including inactive students. Compare names with their multiplicities because two students may share a name. |
| BR-RP-03 | `courses/enrollment-counts` and `courses/top` | Both return all courses with at least one enrollment, ordered by descending count, then title and ID. Empty courses are absent. Archiving a student leaves their enrollment in the count. |
| BR-RP-04 | `courses/average-gpa` | The query averages visible enrolled students' profile GPAs, grouped by **course title**. A student's course grade has no effect. |

Suppose `JAVA-101` and `JAVA-201` share the title “Java Programming”. Each has one learner, with GPAs of 3.00 and 4.00 respectively. The count query returns two rows of one. The GPA query merges the titles into one row at 3.50. Grouping by course ID as well as title would keep the results separate.

See the [registrar routes](../tms-api/src/main/java/et/tms/api/registrar/RegistrarController.java) and the [student](../tms-infrastructure/src/main/java/et/tms/infrastructure/repository/StudentRepository.java), [course](../tms-infrastructure/src/main/java/et/tms/infrastructure/repository/CourseRepository.java) and [enrollment](../tms-infrastructure/src/main/java/et/tms/infrastructure/repository/EnrollmentRepository.java) queries.

## Transcript processing limits · UC-29 and UC-30

These rules describe the current demonstration. A report can reach `READY` without any published marks.

- **BR-TR-01** — Check that the student ID is positive and the student exists. An absent or blank `Idempotency-Key` creates a fresh job. A repeated nonblank key reuses the original job and returns `202`. The key is global within the process. Reusing it for a different existing student can return the first student's report.
- **BR-TR-02** — Request throttling or a full HTTP waiting line yields `429`. If the separate queue of 100 waiting jobs is full, discard the new status and key, then return `503` with `Retry-After: 5`. The queue, statuses and keys are lost on restart.
- **BR-TR-03** — Jobs advance from `QUEUED` to `PROCESSING`, then to `READY` or `FAILED`. Download returns `404` for an unknown job, `409` for any known state except `READY`, and `200` with sample text for `READY`.

See [request handling](../tms-application/src/main/java/et/tms/application/transcript/request/RequestTranscriptHandler.java), [job storage and worker](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/), [request limits](../tms-api/src/main/java/et/tms/api/ratelimit/) and [download logic](../tms-api/src/main/java/et/tms/api/transcripts/TranscriptsController.java).

## Proposed training-center policy

The following decisions need approval before rollout. The current [security configuration](../tms-api/src/main/java/et/tms/api/security/SecurityConfig.java) permits most API routes. The [assessment endpoint](../tms-api/src/main/java/et/tms/api/assessment/AssessmentController.java) returns a fixed sample grade.

| Rule | Proposed decision | Acceptance check |
| --- | --- | --- |
| BR-P-01 | Require an authenticated account for private records. Limit students to their records and trainers to assigned offerings. Reserve publication for registrars. Audit changes with actor, time, reason and prior state. | A trainer assigned only to March cannot view January's roster or publish a result. |
| BR-P-02 | Require an active, visible student and an open offering within its booking window. Resolve active bookings before archiving. Restore a profile as inactive. | Making Meron inactive keeps her January history but blocks a March booking. |
| BR-P-03 | In one transaction, lock the course today or the offering after migration. Recheck eligibility, duplicate and occupancy before inserting. Coordinate capacity edits and eligibility changes with the same transaction rules. Map duplicate writes to `409`. | Two different learners competing for seat 20 receive one `201` and one `409`. Racing a reduction to 19 must also leave bookings within capacity. |
| BR-P-04 | Allow one attempt per student and offering. Withdrawal releases a seat once while intake is open. Completed attempts stay closed. | Withdrawing twice drops January 301 from 20 to 19 once. March 302 retains its separate 16 seats and permits a retake. |
| BR-P-05 | Freeze the eligible roster when a meeting is held. Require one attendance mark per eligible enrollment and held meeting, plus one score in range per required assessment in the same offering. | A cancelled session has no effect. Zero held meetings, a missing attendance mark or a missing score blocks publication. Earned zero is valid. |
| BR-P-06 | Require positive assessment maxima and weights totaling 1.00. Publish a pass only when the unrounded score reaches 60% and attendance reaches 75%. Record policy and evidence with each revision. | See the decision table below. Publishing either outcome completes the attempt. |
| BR-P-07 | Issue one certificate per published pass. Retain prior revisions and revoke the certificate if a correction changes a pass to a fail. Include all published attempts in a transcript snapshot. Require a caller-scoped retry key and check ownership again on download. | Reissuing returns the same serial. A changed request under the same key returns `409`. A fresh transcript includes the corrected failure. |
| BR-P-08 | Divide completions by all non-cancelled attempts and passes by completions. Show “no data” for a zero denominator. | One pass, one fail, one withdrawal and one cancellation produce 2/3 completion (66.67%) and 1/2 passing (50%). |

### Publication decisions for enrollment 701

In January, Meron's quiz carries 40% and her project 60%. Her weighted score is `16/20 × 40 + 45/50 × 60 = 86` percentage points. Attendance is `3/4 = 75%`. Both thresholds are inclusive.

| Quiz | Project | Attendance | Score | Registrar decision | Certificate eligible |
| --- | --- | --- | --- | --- | --- |
| 16/20 | 45/50 | 3/4 | 86% | Publish pass | Yes |
| 16/20 | 45/50 | 2/4 | 86% | Publish fail | No |
| 12/20 | 30/50 | 3/4 | 60% | Publish pass | Yes |
| 12/20 | 29/50 | 4/4 | 58.8% | Publish fail | No |
| 16/20 | Missing | 3/4 | Pending | Request project mark | No |
| 16/20 | 45/50 | One unmarked | 86% | Request attendance mark | No |

## Verification

The [API tests](../tms-api/src/test/java/et/tms/api/TmsApiApplicationTests.java) exercise stale student edits, duplicate and full responses in sequence, capacity reductions, roster scoping and transcript polling. The [test profile](../tms-api/src/test/resources/application-test.properties) uses H2 with Flyway disabled. Verify BR-P-03 with independent transactions against migrated PostgreSQL. After both commit or roll back, compare the row count, course detail, roster, student schedules and registrar count.

[Continue to 06. Domain Modeling →](domain-model.md)
