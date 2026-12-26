# 06. Domain Modeling

[05. Business Rules](business-rules.md) · [07. Database Design](database-design.md) · [Guide](roadmap.md)

**Meron takes Java twice. What should stay the same?** Her student ID and the course code should survive a retake. The second class needs its own roster, trainer, capacity and evidence. January's result must still explain what happened in January.

## The current model

The five [domain entities](../tms-domain/src/main/java/et/tms/domain/entity/) describe the course-level system. The diagram shows their fields and relationships. Services and handlers make most business decisions.

```mermaid
classDiagram
    class Student {
        Long id
        String registrationNumber
        String name
        BigDecimal gpa
        boolean active
        boolean deleted
        long version
    }
    class Course {
        Long id
        String code
        String title
        Integer maxCapacity
    }
    class Enrollment {
        Long id
        Instant enrolledAt
        BigDecimal grade
    }
    class Assessment {
        Long id
        String title
        BigDecimal maxScore
        BigDecimal weight
    }
    class Certificate {
        Long id
        String serialNumber
        Instant issuedAt
    }
    Student "1" -- "0..*" Enrollment : makes
    Course "1" -- "0..*" Enrollment : accepts
    Course "1" -- "0..*" Assessment : defines
    Student "1" -- "0..*" Certificate : receives
    Course "1" -- "0..*" Certificate : identifies
```

| Concept | Identity and meaning | What the current record cannot tell us |
| --- | --- | --- |
| [Student](../tms-domain/src/main/java/et/tms/domain/entity/Student.java) | A registration number identifies a learner to staff. The numeric ID connects their records. `version` protects an edit. | Whether the learner owns a login. A mandatory GPA also obscures the difference between ungraded and a genuine zero. |
| [Course](../tms-domain/src/main/java/et/tms/domain/entity/Course.java) | A code identifies a subject. Two codes can share a title. Capacity currently applies to the whole course. | Who teaches it in January or when bookings close. |
| [Enrollment](../tms-domain/src/main/java/et/tms/domain/entity/Enrollment.java) | A dated link between one student and one course. A null grade is allowed. The pair is unique. | Whether someone withdrew or completed the class. A later attempt at the same course would violate uniqueness. |
| [Assessment](../tms-domain/src/main/java/et/tms/domain/entity/Assessment.java) | A piece of graded work with a maximum and a weight. | Which learner earned 16 out of 20. |
| [Certificate](../tms-domain/src/main/java/et/tms/domain/entity/Certificate.java) | A serial associated with a student, a course and an issue time. | Which attempt qualified, what was published or whether the serial was revoked. |

**Two distinctions matter immediately.** A student can be inactive and still visible. Archiving hides the profile without deleting its enrollments. A profile GPA also differs from an enrollment grade. In the [development data](../tms-infrastructure/src/main/java/et/tms/infrastructure/seeder/DevDataSeeder.java), Abeba has GPA 3.80 and a `CS-101` grade of 4.00. The registrar's current GPA report uses 3.80 for her.

## Proposed model for a scheduled class

Keep `Course` as the catalog entry. Introduce `CourseOffering` for an actual run. Let `Enrollment` identify one learner's attempt in that run. An account can grant access to a profile, while registration can happen before the learner activates an account.

```mermaid
flowchart TD
    C["Course 12 · JAVA-101"] --> J["Offering 301 · January · Hana"]
    C --> M["Offering 302 · March · Abebe"]
    S["Student 42 · Meron"] --> E["Enrollment 701"]
    J --> E
    J --> H["Sessions 801–804"]
    J --> A["Quiz 901 and project 902"]
    H --> T["Attendance for 701"]
    E --> T
    A --> G["Scores for 701"]
    E --> G
    T --> R["Result 1001 · revision 1"]
    G --> R
    R --> K["Certificate serial"]
    R --> D["Transcript item"]
    S -.-> X["Possible later attempt"]
    M -.-> X
```

### Which object decides?

The proposed operations express the business decisions that must stay together. They are design names for future code.

| Owner | Operation and invariant | Example of a rejected change |
| --- | --- | --- |
| Student | `pauseEligibility(reason)` preserves previous attempts. `restore()` keeps the original registration number and resumes as inactive. | Creating a second learner with an archived registration number |
| Offering | `open()` requires a trainer, meetings, a valid booking window and positive capacity. `changeCapacity(limit)` shares the enrollment lock. | Lowering January's limit to 18 after 19 bookings |
| Enrollment | `reserve(student, offering)` checks eligibility, previous attempts, window and capacity together. `withdraw(reason)` releases the place once. | Re-entering January after withdrawal under the pilot policy |
| Session | `confirmHeld()` freezes eligible enrollment IDs after the meeting. Attendance belongs to one of those attempts. | Marking a March student present at January meeting 801 |
| Grading scheme | `approve()` freezes required assessments with positive maxima and weights totaling 1.00. A score must fit its own maximum. | Recording 21 on a 20-point quiz |
| Result | `publish(evidenceVersion, policyVersion)` rechecks completeness and records the decision. `correct(priorRevision, reason)` creates a successor. | Publishing after someone edits a score behind the preview |
| Certificate | `issue(publishedPass)` associates one serial with the qualifying attempt. `revoke(reason)` retains it for verification. | Issuing a second serial for a retry |
| Transcript job | `request(student, requester, key)` captures the selected published revisions. A retry uses that same selection. | Substituting a later correction into an earlier request |

### Values worth naming

- **Booking window.** For offering 301, use `[2026-12-20 08:00, 2027-01-05 17:00)` in `Africa/Addis_Ababa`. The start is included and the close is excluded. Both the window and the offering's state must permit intake.
- **Meeting interval.** Lab 2 from 18:00 to 20:00 on 6 January. Another session may start at 20:00. A session that starts at 19:30 overlaps.
- **Evidence.** Meron has 3 present and 1 absent out of 4 held meetings, a 16/20 quiz and a 45/50 project. An absent mark differs from a missing mark. A score of zero differs from an unentered score.
- **Policy and decision.** `JAN-2027-v1` supplies weights and thresholds. Revision 1 records 86%, 75% attendance and `PASS` under that policy. Preserve the input values as well as the displayed percentages. See [BR-P-05 and BR-P-06](business-rules.md#proposed-training-center-policy).

### Lifecycles

| Record | Proposed transitions | Guard |
| --- | --- | --- |
| Offering | Draft → Open → Closed → In progress → Finished | Stop intake at closing. Finish only when all remaining attempts are finalized. A pre-start cancellation records the reason and cancels active bookings. |
| Session | Planned → Held or Cancelled | Only held meetings contribute to attendance. A meeting cancellation leaves the offering open for teaching. |
| Result revision | Draft → Published → Superseded | A correction retains its predecessor. One revision is current for each published attempt. |
| Certificate | Valid → Revoked | A corrected failure invalidates the qualifying credential. Preserve the old serial. |

```mermaid
stateDiagram-v2
    [*] --> Enrolled : Booking commits
    Enrolled --> Withdrawn : Learner withdraws
    Enrolled --> Cancelled : Staff cancels
    Enrolled --> Completed : Pass or fail published
    Withdrawn --> [*]
    Cancelled --> [*]
    Completed --> [*]
```

An unsuccessful seat request creates no enrollment. A failed academic result still completes an attempt. A corrected result changes the current revision and leaves enrollment 701 completed. A March retake starts a separate history.

## Transcript state already in the application

The current [TranscriptRequest](../tms-application/src/main/java/et/tms/application/transcript/TranscriptRequest.java) carries a student ID and report ID to the worker. [TranscriptStatus](../tms-application/src/main/java/et/tms/application/transcript/TranscriptStatus.java) is the immutable record a client polls. [The store](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/InMemoryTranscriptStatusStore.java) checks the previous state before replacing the record.

```mermaid
stateDiagram-v2
    [*] --> QUEUED : Record requestedAt
    QUEUED --> PROCESSING : Record startedAt
    PROCESSING --> READY : Record completedAt and downloadUrl
    PROCESSING --> FAILED : Record completedAt and errorMessage
    READY --> [*]
    FAILED --> [*]
```

A rejected queue offer discards the new status. The [worker](../tms-infrastructure/src/main/java/et/tms/infrastructure/transcripts/TranscriptWorker.java) attempts to record `FAILED` on a runtime error. A shutdown interrupt stops work without recording a terminal state. Restarting loses all in-memory jobs. Today `READY` means the sample text is available. For official records, require an authorized, stored document built from the saved revisions before that transition.

[Continue to 07. Database Design →](database-design.md)
