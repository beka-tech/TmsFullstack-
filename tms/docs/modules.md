# 03. System Decomposition

[02. Scope and Planning](roadmap.md) · [04. Use Case Design](tms-use-cases.md)

Consider three separate requests in the proposed pilot. A registrar changes the title of `JAVA-101`. The registrar cancels one meeting. A learner withdraws from January. Each action affects a different record. Sorting the work by **who can change which fact** keeps a title edit from rewriting an attempt and a cancelled meeting from releasing a seat.

## Where the work belongs

These are business responsibilities within one application. Several span all four [Maven modules](architecture-design.md). The middle column identifies the current implementation. The last column defines proposed ownership as the pilot grows.

| Responsibility and use cases | Current code and data | Proposed boundary |
| --- | --- | --- |
| Access and audit · UC-01, 35 | [Training authentication](../tms-api/src/main/java/et/tms/api/security/) and [request logging](../tms-api/src/main/java/et/tms/api/web/). Most API routes are open. | Own accounts, role grants and actor identity. Each business operation records its own reason and before/after values. |
| Student records · UC-02–05 | [StudentUseCases](../tms-application/src/main/java/et/tms/application/student/StudentUseCases.java) and [JpaStudentUseCases](../tms-infrastructure/src/main/java/et/tms/infrastructure/service/JpaStudentUseCases.java) read, edit and archive a student. | Own registration number, eligibility and profile version. Return a student ID when registering. Never allocate a seat as part of registration. |
| Catalog · UC-06–07, 15 | [CourseService](../tms-application/src/main/java/et/tms/application/course/CourseService.java) owns code, title and current capacity. It reads an enrollment count before lowering capacity. | Keep code, title and retirement here. Transfer capacity and intake dates to the scheduled offering. |
| Class planning · UC-08–10, 15–17 | No trainer, class run or meeting entity exists. | Own trainers, offering windows, capacity, session times and rooms. Check assignment and room conflicts before moving a meeting. |
| Enrollment · UC-11–14 | [EnrollStudentHandler](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentHandler.java) checks eligibility by existence, duplicate and availability. [JpaEnrollmentRegistry](../tms-infrastructure/src/main/java/et/tms/infrastructure/adapter/JpaEnrollmentRegistry.java) persists the pair. | Own the attempt, seat transition and history. Coordinate changes with class planning under the same capacity lock. |
| Attendance · UC-18–20 | The [schedule](../tms-application/src/main/java/et/tms/application/enrollment/schedule/ScheduleItemDto.java) has code and title only. | Freeze the eligible roster when a session is held. Track a mark per session and enrollment. |
| Assessment and results · UC-21–26 | [Assessment](../tms-domain/src/main/java/et/tms/domain/entity/Assessment.java) defines graded work. [AssessmentController](../tms-api/src/main/java/et/tms/api/assessment/AssessmentController.java) returns a constant sample. | Trainers own draft evidence. Registrars publish and correct results. Publication completes an attempt in the same transaction. |
| Credentials · UC-27–30 | [Certificate](../tms-domain/src/main/java/et/tms/domain/entity/Certificate.java) stores a serial. [Transcript processing](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/) simulates generation in memory. | Issue and revoke a serial against one qualifying attempt. Build each transcript from the published revisions selected at request time. |
| Reporting · UC-31–34 | [JpaRegistrarQueries](../tms-infrastructure/src/main/java/et/tms/infrastructure/service/JpaRegistrarQueries.java) reads counts, profile GPAs and students without enrollments. | Return aggregate outcomes per offering. Keep personal follow-up lists restricted to staff. Reports never change a booking or grade. |

## How one record serves several teams

Arrows show which facts a consumer needs. Solid lines show the current enrollment path. Dashed lines add the proposed teaching and records workflow.

```mermaid
flowchart TD
    S["Student records"] -->|student ID| E["Enrollment"]
    C["Course catalog"] -->|course ID and capacity| E
    E -->|student ID| Q["Student schedule"]
    E -->|course ID| R["Course roster"]
    E -->|counts| G["Registrar reports"]
    C -.-> O["Offering and sessions"]
    O -.-> E
    O -.-> A["Attendance and scores"]
    E -.-> A
    A -.-> P["Published result revision"]
    P -.-> T["Transcript snapshot"]
    P -.-> K["Certificate"]
    P -.-> G
```

Today, `EnrollmentRegistry.studentExists` is also used by [RequestTranscriptHandler](../tms-application/src/main/java/et/tms/application/transcript/request/RequestTranscriptHandler.java). This lets a student with zero courses request the sample text. Official transcript generation needs an additional read of published revisions and authority to see the selected student's record.

## Three handoffs to design explicitly

### A booking becomes a schedule and a roster

1. Student records supplies student 42. The catalog resolves `JAVA-101` to course 12.
2. Enrollment writes one row, for example 701. That ID is the receipt. [CourseEnrollmentService](../tms-infrastructure/src/main/java/et/tms/infrastructure/persistence/CourseEnrollmentService.java) can read the receipt under course 12.
3. [EnrollmentRepository](../tms-infrastructure/src/main/java/et/tms/infrastructure/repository/EnrollmentRepository.java) projects the same row into a code and title for student 42 and an enrollment ID, course ID, student ID and time for the roster.
4. The registrar compares a course count with the roster. There is no separate schedule row to update. If the booking only appears under `/api/enrollments`, check for use of the [legacy in-memory store](../tms-api/src/main/java/et/tms/api/enrollment/legacy/InMemoryEnrollmentService.java).

### A class changes after people have booked · proposed

| Action | Record to change | What must stay intact |
| --- | --- | --- |
| Move the 13 January meeting | Session 802 and affected timetable views | Enrollment 701, the other three dates and the number of occupied seats |
| If Meron withdraws during intake instead of finishing | Enrollment 701 and available January seats | Meron's profile, March capacity and the reason for leaving |
| Cancel March before teaching | Offering 302, its active bookings and upcoming sessions | January's roster and all completed attempts |

### A disputed result changes a credential · proposed

A registrar corrects one attendance mark on 701. Results retains revision 1 and publishes revision 2 under the saved policy. If the new outcome is a failure, credentials revokes the previously valid serial. Verification must reflect that change when the correction commits. An already generated transcript still records the revision it used. A fresh request selects revision 2. The registrar can trace the correction to the original attempt through UC-35.

[Continue to 04. Use Case Design →](tms-use-cases.md)
