# 09. API and UI Design

[08. Architecture Design](architecture-design.md) · [Guide](roadmap.md) · [Use cases](tms-use-cases.md)

**[Open the registrar prototype](registrar-prototype.html)** in a local browser. Confirm January, reset, then select the option that lets Dawit take the last seat. Choose March and check Meron's new timetable. The prototype uses fictional data and makes no API calls.

The repository contains the REST API and its Scalar reference at `/docs`. The staff and learner screens below are proposals. The first part shows which interactions can use the existing controllers. The second defines the contracts needed for scheduled classes and academic records.

## Screen map

| Screen | Primary interaction | What the user sees after the action |
| --- | --- | --- |
| Student records · UC-02–05 | Look up a learner, edit profile or register | Current detail shows ID, name, GPA and version. Registration number, eligibility and new registration need additional operations. |
| Catalog · UC-06–07, 15 | Search by code or title, edit a limit, choose a class | Show occupied seats and capacity. Recheck availability on confirmation. Display a conflict beside the edited limit. |
| Enrollment desk · UC-11–14 | Select learner and course, review, confirm | Show the returned receipt ID and refreshed schedule. Keep the selected learner on a conflict. The prototype adds proposed offering selection. |
| Teaching · UC-16–23 | Choose an assigned class, session and roster | Show present, absent and pending marks. Highlight scores above the maximum and required marks still missing. Proposed. |
| Publication · UC-24–28 | Review evidence, publish, correct or issue | Show policy, revision, decision and certificate validity. A correction requires a reason. Proposed. |
| My records · UC-12, 25, 29–30 | View schedule or request a transcript | Current schedule shows courses. Current transcript is a text demo. A personal timetable and official records need authorization and new data. |
| Registrar reports · UC-31–35 | Compare totals, follow up and investigate | Label current averages “Student GPA by course title”. Show completion, pass rate and audit history separately when available. |

## Current API

All paths are relative to the API host, typically `http://localhost:8080` during development. For executable examples see [students](../requests/students.http), [courses](../requests/courses.http), [enrollments](../requests/enrollments.http) and [transcripts](../requests/transcripts.http). Replace sample IDs with values from your database.

### Student and course selection

| Interaction | Method and path | Contract detail |
| --- | --- | --- |
| Choose a student | `GET /api/students?page=1` | `content` contains `id`, `name` and `gpa`. Pages start at 1, size 20. The registrar `GET /api/registrar/students` slice omits the total. |
| Read and edit | `GET /api/students/{id}` and `PUT /api/students/{id}` | Send `{"name":"Meron Bekele","gpa":3.50,"version":3}` using the version read. Use the returned version for the next edit. On `409` show both versions and let the user review. |
| Archive | `DELETE /api/students/{id}` | `200` with no body. Remove the row from ordinary results. The deleted list is `GET /api/admin/students/deleted`. No restore route exists. |
| Search courses | `GET /api/v2/courses?search=java&page=1&pageSize=10&orderBy=code&descending=false` | Read `data`, `meta` and `links`. Follow `next` or `prev` to keep the search. The default page size is 20 and maximum is 50. Sort by title, code or maxCapacity. |
| Look up one course | `GET /api/v2/courses/JAVA-101` or `GET /api/courses/12` | V2 GET takes a **code**. Unversioned detail takes a numeric **ID** and includes action links. Some link fields are currently out of order in [CourseAssembler](../tms-api/src/main/java/et/tms/api/course/CourseAssembler.java). |
| Create | `POST /api/courses` | Send `{"code":"JAVA-101","title":"Java Programming","maxCapacity":20}`. Expect `201` with `Location` or `409` for an existing code. |
| Edit | `PUT /api/v2/courses/12` or `PUT /api/courses/12` | Both take a numeric ID, title and maxCapacity. The controller returns `204`. A limit below the observed count returns `409`. |
| Delete an unused course | `DELETE /api/courses/12` | Expect `204` on success. A referenced course can cause a database error. Hide destructive actions where dependencies are known. |

See the [student controller](../tms-api/src/main/java/et/tms/api/student/StudentController.java), [course controller](../tms-api/src/main/java/et/tms/api/course/CourseController.java) and [v2 course controller](../tms-api/src/main/java/et/tms/api/course/v2/CoursesV2Controller.java). The unversioned and deprecated v1 course lists use `items` with top-level pagination. The v2 envelope applies to the v2 course list.

### A persistent booking

The following example assumes an existing student 42 and an available course 12. The current request cannot select a month.

```http
POST /api/v2/enrollments
Content-Type: application/json

{"studentId":42,"courseCode":"JAVA-101"}
```

```http
HTTP/1.1 201 Created
Location: http://localhost:8080/api/v2/enrollments/42/schedule
Content-Type: application/json

{"enrollmentId":701,"studentId":42,"courseCode":"JAVA-101"}
```

The [v2 controller](../tms-api/src/main/java/et/tms/api/enrollment/v2/EnrollmentsController.java) points `Location` at the student's schedule. The following examples assume one enrolled course for this student.

| Read after confirmation | Expected response |
| --- | --- |
| `GET /api/v2/enrollments/42/schedule` | `{"studentId":42,"courses":[{"courseCode":"JAVA-101","title":"Java Programming"}]}` |
| `GET /api/courses/12/enrollments/701` | `{"id":701,"courseId":12,"studentId":42,"enrolledAt":"2026-12-21T07:15:00Z"}` |
| `GET /api/courses/12/enrollments` | Array of roster rows ordered by enrollment ID. Check that `id=701` occurs once. |

Use the receipt's `enrollmentId` as the roster row's `id`. The schedule URL contains **student** ID 42. Posting to the course roster yields `405`. Posting to `/api/enrollments` writes to an unrelated in-memory demo.

**Full course response.** Use the stable `type` URI to select the action. The following ProblemDetail example shows the fields the client needs.

```json
{
  "type": "https://tms.local/errors/course_full",
  "title": "Enrollment rejected",
  "status": 409,
  "detail": "Course 'Java Programming' is full (capacity 20)."
}
```

| Response | UI action |
| --- | --- |
| `400` with `errors.studentId` or `errors.courseCode` | Keep the form. Show the first message by each invalid field and focus the first error. |
| `404 student_not_found` or `course_not_found` | Refresh the affected selection. Preserve the other selection. |
| `409 already_enrolled` | Show “Already enrolled” and open the existing schedule. Verify the receipt on the roster. |
| `409 course_full` | Refresh availability and allow another selection. Require fresh confirmation for a different class. |
| Network timeout | Show “Checking enrollment”. Read the schedule and roster to resolve the uncertain outcome. |
| `429` | Wait for `Retry-After`. Suppress repeated clicks. Include the returned `X-Correlation-Id` when reporting a persistent failure. |

### Transcript status and download

[TranscriptsController](../tms-api/src/main/java/et/tms/api/transcripts/TranscriptsController.java) accepts an optional retry key. Generate a fresh one for each distinct request and retain it across retries of that request. A missing key creates a new job each time. Current keys are shared across the entire process. The `X-Api-Key` header selects a rate tier and supplies no student identity.

```http
POST /api/v2/transcripts
Idempotency-Key: meron-transcript-2027-01-a
Content-Type: application/json

{"studentId":42}
```

```http
HTTP/1.1 202 Accepted
Location: http://localhost:8080/api/v2/transcripts/0f45bc671a09/status
Retry-After: 5
Content-Type: application/json

{
  "reportId": "0f45bc671a09",
  "studentId": 42,
  "state": "QUEUED",
  "requestedAt": "2027-01-28T07:00:00Z",
  "startedAt": null,
  "completedAt": null,
  "downloadUrl": null,
  "errorMessage": null
}
```

A replay also returns `202` and can already contain a terminal state. Read `state` first.

```text
My records   /   Transcript request                       0f45bc671a09
Meron Bekele · Student 42

Processing       Requested 28 Jan 2027, 10:00 Addis Ababa time
                 Checking again in 5 seconds                [Stop checking]
```

- For `QUEUED` and `PROCESSING`, GET the returned `Location` after the indicated delay. Use a five-second interval as the UI default for subsequent polls. Stop checking when the view closes. This only stops polling.
- For `READY`, show **Download sample text** and follow `downloadUrl`, here `/api/v2/transcripts/0f45bc671a09/download`. The current body is `Transcript 0f45bc671a09 for student 42`.
- For `FAILED`, stop polling and offer a new request. Show a safe message and the report ID. A premature download returns `409` with a text body. Unknown reports return `404`.
- A full job queue returns `503` and `Retry-After: 5`. Retry the POST with the same key after the delay. See [submission and worker limits](architecture-design.md#decision-3--separate-http-load-from-background-jobs).

## Proposed API for the training center

These routes are **design targets**. Keep the existing course-code booking on a [designated offering](database-design.md#proposed-migration-to-scheduled-classes) while adding explicit class selection. Under the [versioning policy](api-versioning-policy.md), a new required field on an existing call would break its contract. Apply the same review before requiring retry keys, changing GPA nullability in published responses or changing existing status codes.

| Step | Proposed operation and input | Success and recovery |
| --- | --- | --- |
| Register | `POST /api/students` with `{"registrationNumber":"TMS-2027-0042","name":"Meron Bekele"}` | `201` and `Location: /api/students/42`. Retrieve the existing profile on duplicate number. An ungraded learner needs the [GPA migration](database-design.md#proposed-migration-to-scheduled-classes). |
| Choose | `GET /api/v2/courses/12/offerings` | Return class IDs, batch codes, trainers, windows, occupied seats, limits and meeting previews. Include time offsets. Show empty or closed classes explicitly. |
| Confirm | `POST /api/v2/offerings/301/enrollments` with `{"studentId":42}` | `201` with the receipt below. On `409 offering_full` refresh both choices. Leave March unselected. |
| Verify | `GET /api/v2/offerings/301/roster` and `GET /api/v2/students/42/timetable` | One receipt row and four upcoming January meetings. Deny an unrelated trainer or student. |
| Withdraw | `POST /api/v2/enrollments/701/withdrawal` with a reason | Update the roster once. A repeated submission must leave the count unchanged. |
| Mark a held session | `PUT /api/v2/sessions/801/attendance/701` with `{"status":"PRESENT"}` | Save one mark. Reject a different offering's enrollment. |
| Score work | `PUT /api/v2/assessments/901/scores/701` with `{"score":16}` | Update one draft score. Keep a zero and flag scores above 20. |
| Review and publish | `GET /api/v2/enrollments/701/result-preview` then `POST /api/v2/enrollments/701/results` with `{"evidenceVersion":6,"policyVersion":"JAN-2027-v1"}` | Publish one revision. On stale evidence or incomplete inputs, refresh the preview and require review. |
| Issue and verify | `POST /api/v2/enrollments/701/certificate` then `GET /api/v2/verification/certificates/{serial}` | Issue only for a published pass. The public result discloses validity, course and issue date. |

**Proposed receipt for the successful January branch**

```json
{
  "enrollmentId": 701,
  "studentId": 42,
  "offeringId": 301,
  "status": "ENROLLED",
  "enrolledAt": "2026-12-21T10:15:00+03:00"
}
```

**Proposed publication screen for the same attempt**

```text
JAVA-101   /   January 2027   /   Enrollment 701
Meron Bekele · Student 42                       Draft · Evidence version 6

Quiz                 16 / 20       40% weight                32 points
Project              45 / 50       60% weight                54 points
Attendance            3 / 4        75% required                 75%

Provisional pass     86% overall   Policy JAN-2027-v1
                                            [Review evidence]  [Publish]
```

Show **Publish** only to the registrar. If the project score is missing, replace the decision with “Project score required”, disable publication and link to the missing input. After publishing, show the revision and date, then allow certificate issuance for a pass. A failure still appears in the student's published history.

## Contract checks before connecting a frontend

- Compare generated routes with the [OpenAPI package filters](../tms-api/src/main/java/et/tms/api/docs/OpenApiConfig.java). The v2 group currently covers courses and enrollment, omitting transcripts. The unversioned group covers course paths only.
- Test a keyboard-only booking, a narrow screen, a confirmed last seat, a conflict and an empty search. Announce changes in words, keep focus on the next action and preserve the selected learner on error.
- Use [the current API tests](../tms-api/src/test/java/et/tms/api/TmsApiApplicationTests.java) for existing response shapes. Add PostgreSQL concurrency, authorization and restart tests before promising the proposed outcomes.

[Return to the TMS design guide](roadmap.md)
