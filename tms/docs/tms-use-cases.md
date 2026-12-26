# 04. Use Case Design

[03. System Decomposition](modules.md) · [05. Business Rules](business-rules.md) · [Guide](roadmap.md)

**Start with a real decision at the registration desk.** Abeba asks for a place in `SEM-101`. The registrar sees seats available. What is enough evidence to tell Abeba she has a place?

## UC-11 · Reserve a seat and prove the booking

**Current path.** A staff client has an existing student ID and a course code. The request is triggered by the learner's confirmation. Use a disposable, freshly seeded development database for this exercise. It creates persistent bookings.

1. Call `GET /api/students?page=1`. Find Abeba Tesfaye, Bekele Alemu and Dawit Haile. Keep their returned IDs. Save the course ID from `GET /api/v2/courses/SEM-101`. Expect capacity 2 and count 0 in a fresh [catalog](../tms-infrastructure/src/main/java/et/tms/infrastructure/seeder/CatalogSeeder.java).
2. [Submit the v2 enrollment](../requests/enrollments.http) for Abeba with `courseCode` set to `SEM-101`. Keep the `enrollmentId` from the `201` body and follow `Location`. Abeba's schedule should now include the seminar alongside `CS-101` and `CS-201`.
3. Open `GET /api/courses/{courseId}/enrollments/{id}` using the course ID and returned enrollment ID. Match the student and course. This is the receipt the registrar can verify.
4. Enroll Bekele. Check that `GET /api/courses/{courseId}/enrollments` has two rows and the count for Capstone Showcase Seminar in `GET /api/registrar/courses/enrollment-counts` is 2.
5. Repeat Abeba's request, then try Dawit. Expect `409 already_enrolled` for Abeba and `409 course_full` for Dawit. Both responses leave the same two rows. Dawit's schedule still contains only his original `CS-201`.

**Alternatives.** Invalid input gets field errors. An unknown course or student gets `404`. After a timeout, read the schedule and roster before submitting again. An empty schedule by itself cannot prove a student exists. The current schedule query can return an empty collection for an unknown ID.

**Acceptance evidence.** The walkthrough exercises success, duplicate and full responses (BR-EN-06, 04 and 05). Compare the [handler](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentHandler.java) with `v2EnrollmentSupportsCourseReadsAndEnforcesCapacity` and `v2EnrollmentReturnsLocationOfStudentSchedule` in the [API tests](../tms-api/src/test/java/et/tms/api/TmsApiApplicationTests.java). For BR-EN-01–03 see `invalidV2EnrollmentReturnsFieldErrors` and `missingResourcesAreRenderedAsNotFound`. A simultaneous race needs the [proposed database protocol](database-design.md#reserve-the-last-seat-in-one-transaction).

## UC-11 extension · Choose between January and March

**Proposed path.** On 21 December 2026, Meron confirms a place in January's Java class. Her profile is active. Intake is open. Hana's January roster shows 19/20 and Abebe's March roster shows 0/16.

```mermaid
sequenceDiagram
    actor R as Registrar
    participant E as Enrollment
    participant DB as PostgreSQL
    R->>E: Book student 42 in offering 301
    E->>DB: Lock 301 and student 42, then recheck intake and prior attempts
    alt One seat remains
        E->>DB: Create 701 and commit
        E-->>R: 201, receipt 701
        R->>E: Check January roster and Meron's timetable
    else Dawit took the last seat first
        E->>DB: End without inserting
        E-->>R: 409 offering_full
        R->>E: Read March 302 availability
    end
```

**Exit condition.** On success Meron sees four January meetings and enrollment 701 appears once. If Dawit wins, the registrar keeps Meron selected and asks whether she wants March. Meron has no booking until she confirms a class. [Try both outcomes in the local prototype](registrar-prototype.html).

## UC-23, UC-24 and UC-26 · Publish and correct an outcome

**Proposed path.** Hana has marked four held sessions and entered two scores for 701. The registrar opens the preview. The policy requires at least 60% overall and 75% attendance.

1. Check the preview against the [publication decision table](business-rules.md#publication-decisions-for-enrollment-701). With 16/20, 45/50 and three attendances, expect 86% and 75%. Missing work must identify the exact assessment or meeting.
2. Publish using the evidence version returned by the preview. A concurrent edit makes that version stale. Reload the evidence and ask the registrar to review the changed decision.
3. Save revision 1 and complete enrollment 701 together. The student can see the published pass. Issuing a certificate creates a serial that refers to the qualifying attempt.
4. A signed correction changes one present mark to absent. Preserve the reason and revision 1. Publish revision 2 with 50% attendance and the same 86% score. The result now fails. Revoke the serial and show the failure on the next transcript.

**Exit condition.** The registrar can explain the new outcome from the change history. Management counts one completed attempt and zero passes. The previous transcript remains tied to the evidence selected at its request time.

## UC-29 and UC-30 · Request, retry and collect a transcript

**Current demo.** A client submits an existing student's ID and a fresh retry key. The [controller](../tms-api/src/main/java/et/tms/api/transcripts/TranscriptsController.java) returns `202`. Save `Location` and wait the supplied `Retry-After` interval.

| What the client observes | What to do | Evidence |
| --- | --- | --- |
| The POST timed out | Repeat the same body and key. | An accepted request can be recovered under the same report ID while the process retains it. |
| `QUEUED` or `PROCESSING` | Poll the status URL again after a delay. | The download action remains unavailable. |
| `READY` | Follow `downloadUrl`. | The current response is sample text containing the report and student IDs. |
| `FAILED` | Stop polling. Show the failure and offer a new request with a new key. | Reusing the old key retrieves the same failed job. |
| `429` or `503` with `Retry-After` | Wait, then retry the operation that failed. | A full worker queue discards the rejected job. A throttled status read needs only another GET. |
| Status URL returns `404` | Check the reference and whether the application restarted. | The in-memory job may be gone. Confirm before requesting another. |

**Official records proposal.** Authenticate the requester, check ownership, select the current published revision of each completed attempt, retain failures and exclude drafts. Make retries survive restarts. A key used with a changed request must return a conflict. Today retry keys are global within the process. Use a different key for every distinct request and student.

## Use-case catalog

The actor describes intended responsibility. **Current** means the operation exists. **Partial** identifies a missing step. **Demo** uses a sample or temporary store. **Proposed** needs implementation. The current [access configuration](../tms-api/src/main/java/et/tms/api/security/SecurityConfig.java) does not enforce this role model.

### Registration and course setup

| ID | Actor and goal | Coverage and observable outcome |
| --- | --- | --- |
| UC-01 | Admin grants or removes access | **Proposed.** A removed trainer loses roster access on the next request. Existing marks retain their author. |
| UC-02 | Registrar registers a learner | **Proposed.** Submitting `TMS-2027-0042` twice yields one student and a duplicate conflict. No seat is used. |
| UC-03 | Registrar corrects a profile | **Current.** Save name, GPA and version. An older version receives `409`. |
| UC-04 | Registrar pauses eligibility | **Proposed.** Block new enrollments while preserving January history. |
| UC-05 | Registrar archives a student, admin restores | **Partial.** Soft deletion and deleted listings exist. Restore the original ID as inactive through a new operation. |
| UC-06 | Registrar maintains courses | **Partial.** Create, edit and delete exist. Retire a used code while preserving history in the proposed catalog. |
| UC-07 | Learner finds a class | **Partial.** Search by title or code today. Choose by trainer and dates after offerings arrive. |
| UC-08 | Registrar registers a trainer | **Proposed.** Reject a reused staff number. Assign only active trainers. |
| UC-09 | Registrar plans a class | **Proposed.** Set a unique batch per course, trainer, window and capacity. Reject reversed dates. |
| UC-10 | Registrar opens, starts or cancels a class | **Proposed.** Cancelling March before teaching closes its bookings and keeps January unchanged. |

### Booking and teaching

| ID | Actor and goal | Coverage and observable outcome |
| --- | --- | --- |
| UC-11 | Registrar reserves a seat | **Partial.** Course-level booking works. Add atomic capacity checks, dated offerings and authorized self-service. |
| UC-12 | Student checks their schedule | **Partial.** Current rows have codes and titles. A timetable needs session times and rooms. |
| UC-13 | Registrar or assigned trainer checks a roster | **Partial.** Current rows identify course bookings. A teaching roster needs active attempts for one offering. |
| UC-14 | Learner withdraws or registrar cancels | **Proposed.** Record reason and actor. Two requests release only one place. |
| UC-15 | Registrar changes capacity | **Partial.** A course edit cannot go below the observed count. Add the shared lock and offering limit. |
| UC-16 | Registrar schedules a meeting | **Proposed.** Lab 2 occupied 18:00–20:00 rejects a 19:00 start. A 20:00 start is valid if the trainer is free. |
| UC-17 | Registrar reschedules or cancels a meeting | **Proposed.** Both timetables change. The enrollment remains. |
| UC-18 | Assigned trainer confirms teaching | **Proposed.** After the meeting ends, mark it held and capture one eligible roster, even on retry. |
| UC-19 | Trainer records attendance | **Proposed.** One mark per eligible enrollment per held session. Record the reason for a correction. |
| UC-20 | Learner or trainer reviews attendance | **Proposed.** Three present and one absent show 75%. An unmarked meeting remains pending. |

### Results, credentials and oversight

| ID | Actor and goal | Coverage and observable outcome |
| --- | --- | --- |
| UC-21 | Trainer defines graded work | **Proposed.** Approve weights 0.40 and 0.60 before scoring. Reject a total of 0.90. |
| UC-22 | Trainer enters a score | **Proposed.** Accept zero on the quiz, reject 21/20, and keep a missing score pending. |
| UC-23 | Trainer or registrar previews results | **Proposed.** List missing inputs by name. Preview leaves the attempt open. |
| UC-24 | Registrar publishes | **Proposed.** Two simultaneous submissions leave one initial revision. Pass and fail both complete the attempt. |
| UC-25 | Learner reads results | **Demo.** The current assessment route always shows the same A. Personal results need published revisions. |
| UC-26 | Registrar corrects a decision | **Proposed.** Require a reason and prior revision. Keep both decisions auditable. |
| UC-27 | Registrar issues a certificate, student retrieves it | **Proposed.** A repeated issue for one pass returns the same serial. |
| UC-28 | Verifier checks a serial, registrar revokes it | **Proposed.** Disclose validity, course and issue date. Keep personal marks private. |
| UC-29 | Learner or registrar requests a transcript | **Demo.** An existing student can trigger a job. Add authorized selection of published attempts. |
| UC-30 | Requester tracks and downloads | **Demo.** Poll the supplied status URL. Only a ready job returns text. |
| UC-31 | Registrar reconciles bookings | **Current.** Match roster size and counts by using a distinct course title. Empty courses are absent from the report. |
| UC-32 | Registrar finds learners with no enrollments | **Current.** Both queries return the same names including repetitions. Use stable IDs before contacting anyone. |
| UC-33 | Manager measures outcomes | **Proposed.** One pass, one fail, one withdrawal and one cancellation yield 66.67% completion and 50% passing. |
| UC-34 | Registrar distinguishes GPA from class scores | **Partial.** Today the report averages learner GPAs by title. Add a separate offering report where 86, 0 and one pending result average 43%. |
| UC-35 | Registrar or admin investigates a dispute | **Proposed.** Trace the changed credential to a result, enrollment, actor and reason. Separate account history from academic evidence. |

[Continue to 05. Business Rules →](business-rules.md)
