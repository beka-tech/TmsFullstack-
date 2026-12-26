# 02. Scope and Planning

**What should the registrar be able to promise Meron?** When she walks away with a confirmed seat, her name belongs on the roster, the last place is gone, and her schedule shows the same course. The training center should be able to explain every one of those facts from the same enrollment.

That is the first release goal for this Training Management System (TMS). The next two releases let the center teach multiple runs of a course and produce a verifiable academic record.

## TMS design guide

| Stage | Decision to make |
| --- | --- |
| **02. Scope and Planning** | Which promises can the center make in each release? |
| [03. System Decomposition](modules.md) | Who owns the learner, the seat, the result and the document? |
| [04. Use Case Design](tms-use-cases.md) | What happens when a registrar, learner or trainer completes one of 35 tasks? |
| [05. Business Rules](business-rules.md) | Which request wins the last seat? When can staff publish a pass? |
| [06. Domain Modeling](domain-model.md) | How do January and March stay separate under one course code? |
| [07. Database Design](database-design.md) | Which keys and transactions preserve each attempt as the schema changes? |
| [08. Architecture Design](architecture-design.md) | Where do checks, commits, cache updates and background work happen? |
| [09. API and UI Design](api-ui-design.md) | What does the client send, display and do when a request fails? |

**How to read the guide.** Current behavior comes from the Java code, tests and Flyway migrations in this repository. A **demo** runs with sample data or temporary storage. A **proposal** describes a change to approve and build. All screens are design proposals. [Try the registrar prototype](registrar-prototype.html) locally with sample data.

## Two examples, two purposes

**Check the existing system.** In a fresh development database, [DevDataSeeder](../tms-infrastructure/src/main/java/et/tms/infrastructure/seeder/DevDataSeeder.java) creates five students and four enrollments. [CatalogSeeder](../tms-infrastructure/src/main/java/et/tms/infrastructure/seeder/CatalogSeeder.java) includes `SEM-101`, the two-seat Capstone Showcase Seminar. Use this small class to check booking, duplicate rejection, capacity and reports without creating a full class of twenty.

**Design the center's pilot.** Use the following fictional records throughout sections 03–09. These IDs are examples. Use returned IDs in a running environment.

| Record | Example | What this tests |
| --- | --- | --- |
| Student 42 | Meron Bekele, `TMS-2027-0042` | A learner keeps one identity across attempts. |
| Course 12 | `JAVA-101`, Java Programming | A catalog entry can outlive a teaching period. |
| January 301 | Hana, Lab 2, four Wednesdays in January 2027, 19 of 20 seats booked | Meron and Dawit both see one seat. Only one can take it. |
| March 302 | Abebe, 16 seats free | Staff can offer another run without transferring anyone automatically. |
| Enrollment 701 | Meron's successful January attempt | The roster, marks, publication and credential refer to this attempt. |

Today the [enrollment command](../tms-application/src/main/java/et/tms/application/enrollment/enroll/EnrollStudentCommand.java) takes a student ID and course code. It cannot distinguish January from March. **An offering is one scheduled run of a course.** Introduce offerings before advertising two intakes under one code.

## Delivery plan

The proposed pilot serves one training center. Begin with registrar-assisted booking. Add student self-service after the center approves who may reserve or withdraw a seat. Release order follows data dependencies. Dates for the example classes are independent of engineering deadlines.

| Release | Already available | Work in scope | Exit demonstration |
| --- | --- | --- | --- |
| **R1 · Register and book** | Student lookup, versioned edits and soft deletion. Course maintenance. Persistent v2 booking, schedule, roster and registrar reports. | Authenticate staff and restrict private operations. Register a learner without assigning a grade. Check eligibility. Serialize booking and capacity edits. Reconcile cached and live reads. | Register Meron once. Race two learners for one seat on PostgreSQL. Exactly one booking commits. Both staff and student views agree after refresh. |
| **R2 · Run classes** | The current schedule lists course codes and titles. | Add trainers, offerings, session times, withdrawals, attendance and timetable views. Migrate the old course-level bookings. | Fill January while March still has 16 seats. A withdrawal frees one seat once. Hana marks only her own class. Cancelling one meeting leaves the booking intact. |
| **R3 · Publish records** | Assessment and certificate tables, a fixed result sample and an in-memory transcript worker. | Record individual scores, review evidence, publish revisions, issue and revoke certificates, persist transcript jobs and report outcomes. | Publish 86% with 3 of 4 meetings attended under the sample policy. Correct attendance to 2 of 4. Preserve both decisions, revoke the certificate and include the corrected failure on a fresh transcript. |

**Outside this pilot** are fee collection, refunds, scholarships, multi-campus administration, course materials and automated notifications. The [payment settings](../tms-api/src/main/java/et/tms/api/config/PaymentProperties.java) supply configuration only. No payment is required to reserve a seat in this design.

## First implementation sequence

| Order | Work and owner | Evidence that closes the task |
| --- | --- | --- |
| 1 | Administrator and API team establish account roles and record ownership (UC-01, UC-35). | A student cannot read a peer's schedule or transcript. Only the administrator can see archived profiles. |
| 2 | Registrar and student-records team agree on registration and ungraded GPA (UC-02–05). | A repeated registration number returns a conflict. A new learner has no GPA. A real 0.00 remains distinguishable. |
| 3 | Catalog and enrollment maintainers implement one seat-allocation transaction (UC-06, UC-11, UC-15). | A duplicate and a full class give different errors. A concurrent capacity reduction cannot leave more bookings than seats. |
| 4 | Registrar verifies reads against the same booking (UC-07, UC-12, UC-13, UC-31, UC-32, UC-34). | Compare the enrollment ID on the receipt and roster, the code on the schedule, both catalog counts and the registrar total. A rollback changes none of them. |

Run steps 1 and 2 in parallel with a database concurrency test for step 3. Keep real student records out of the pilot until access controls work. Before R2, reconcile every migrated enrollment against its original student, course, grade and timestamp.

## Decisions for the center

| Decision owner | Working assumption | Consequence if it changes |
| --- | --- | --- |
| Registrar | A withdrawal closes that attempt. A learner may retake a later offering. | Same-class re-entry needs a reinstatement rule and history. |
| Training coordinator | A single trainer leads each offering. Each held meeting counts once. | Team teaching or excused absences change roster rights and the attendance denominator. |
| Academic lead | The example uses 60% weighted score and 75% attendance, both inclusive. | Agree on policy versions, retakes and the GPA scale before publishing. Retain the original policy on corrections. |
| Records officer | Public verification returns validity, course and issue date. | Approve disclosure, retention and download expiry before issuing live credentials. |

[Continue to 03. System Decomposition →](modules.md)
