# TMS project design

The registrar sees one seat left in January's Java class. Meron and Dawit both want it. Follow the decision from project scope through the database transaction to the message each learner receives.

| Roadmap stage | TMS deliverable |
| --- | --- |
| [02. Scope and Planning](roadmap.md) | Three releases with acceptance checks for the training center |
| [03. System Decomposition](modules.md) | Ownership of the student, course, offering, enrollment and credential |
| [04. Use Case Design](tms-use-cases.md) | 35 workflows and a two-seat exercise with the seeded seminar |
| [05. Business Rules](business-rules.md) | Booking decisions, reporting boundaries and a proposed grading policy |
| [06. Domain Modeling](domain-model.md) | Current entities and a model for repeat attempts and corrections |
| [07. Database Design](database-design.md) | PostgreSQL through V9, a verification query and proposed migrations |
| [08. Architecture Design](architecture-design.md) | Transaction boundaries, course caching and transcript processing |
| [09. API and UI Design](api-ui-design.md) | HTTP contracts, recovery actions and a [clickable registrar prototype](registrar-prototype.html) |

These chapters distinguish working endpoints, demos and proposed features. The general software development guide below uses illustrative examples and its own step numbering.

# 1. The complete software development roadmap

This is the big picture I recommend keeping somewhere accessible.

```text
                 BUSINESS IDEA
                       │
                       ▼
          01. Requirements Analysis
                       │
                       ▼
          02. Scope and Planning
                       │
                       ▼
          03. System Decomposition
                       │
                       ▼
          04. Use Case Design
                       │
                       ▼
          05. Business Rules
                       │
                       ▼
          06. Domain Modeling
                       │
                       ▼
          07. Database Design
                       │
                       ▼
          08. Architecture Design
                       │
                       ▼
          09. API and UI Design
                       │
                       ▼
          10. Technology Selection
                       │
                       ▼
          11. Project Foundation
                       │
                       ▼
          12. Feature Implementation ◄──────┐
                       │                    │
                       ▼                    │
          13. Testing and Review            │
                       │                    │
                       ▼                    │
          14. Integration                   │
                       │                    │
                       ▼                    │
          15. Deployment                    │
                       │                    │
                       ▼                    │
          16. Monitoring and Feedback ──────┘
```

These stages give you an order of thinking. You can revisit earlier stages as you discover new information.

Let's go through each stage using TMS as our example.

---

# PHASE 1 — Understand the problem

## Step 1. Requirements analysis

Before opening IntelliJ or VS Code, understand the business.

Imagine a university approaches you and says:

> We need a system to manage our students, courses, examinations, payments and academic records.

Your first responsibility is to discover what the business actually needs.

### Identify the actors

| Actor | Responsibilities |
|---|---|
| Administrator | Manage the system |
| Registrar | Manage students and academic records |
| Student | Register, enroll and view results |
| Instructor | Manage assessments and grades |
| Finance officer | Manage payments |
| Department head | Approve academic activities |

### Identify functional requirements

These describe what the system should do.

- Register students.
- Create courses.
- Assign instructors.
- Enroll students.
- Record grades.
- Generate transcripts.
- Process payments.
- Generate reports.

### Identify non-functional requirements

These describe how the system should operate.

- How many users will access it concurrently?
- How quickly should requests complete?
- What happens when a server crashes?
- How long must records be retained?
- Which information is confidential?
- How much downtime is acceptable?
- How will backups and recovery work?

**Deliverable**

```text
docs/
└── requirements.md
```

You now have a written description of the problem.

---

# PHASE 2 — Define the scope

## Step 2. Decide what to build first

Large systems become overwhelming when everything appears equally important.

Divide the requirements into releases.

For example:

| Feature | Release 1 | Release 2 | Release 3 |
|---|:---:|:---:|:---:|
| Authentication and permissions | ✅ | | |
| Student management | ✅ | | |
| Course management | ✅ | | |
| Enrollment | ✅ | | |
| Assessment | | ✅ | |
| Grade management | | ✅ | |
| Transcripts | | ✅ | |
| Payments | | | ✅ |
| Notifications | | | ✅ |
| Advanced reporting | | | ✅ |

The first release should provide a small, usable business outcome.

This is your **Minimum Viable Product (MVP)**.

The exact priorities depend on the university's needs.

**Deliverable**

```text
docs/
├── requirements.md
└── roadmap.md
```

---

# PHASE 3 — Break the system into modules

## Step 3. Identify business capabilities

Organize the system according to what the business does.

```text
                    TMS
                     │
    ┌────────────────┴────────────────┐
    │                                 │
 Academic Management          Administrative Services
    │                                 │
    ├── Students                      ├── Identity
    ├── Courses                       ├── Payments
    ├── Enrollment                    ├── Notifications
    ├── Assessment                    ├── Reporting
    ├── Grades                        └── Audit
    └── Transcripts
```

Each module should have a clear responsibility.

| Module | Owns |
|---|---|
| Identity | Accounts, roles and permissions |
| Student | Student profiles |
| Course | Course definitions |
| Enrollment | Registration relationships |
| Assessment | Exams and assignments |
| Grade | Academic results |
| Transcript | Transcript generation and tracking |
| Payment | Financial transactions |
| Notification | Message delivery |

This is where you start thinking like a software architect.

## Step 4. Identify dependencies between modules

Some features require other features to exist first.

```text
                  Identity
                     │
           ┌─────────┴─────────┐
           ▼                   ▼
        Students            Courses
           │                   │
           └─────────┬─────────┘
                     ▼
                 Enrollment
                     │
                     ▼
                 Assessment
                     │
                     ▼
                   Grades
                     │
                     ▼
                Transcripts
```

This diagram helps you determine the implementation order.

You can also identify independent features that can be developed in parallel.

For example, student management and course management can largely be developed independently.

**Deliverable**

```text
docs/
├── requirements.md
├── roadmap.md
└── modules.md
```

---

# PHASE 4 — Design individual use cases

Once you understand the whole system, zoom into one module.

Let's choose enrollment.

## Step 5. Identify use cases

```text
Enrollment Module
│
├── Enroll student
├── Cancel enrollment
├── Transfer enrollment
├── View student schedule
├── View course participants
└── View enrollment history
```

Now select one use case.

### Use Case — Enroll student

| Question | Answer |
|---|---|
| Who performs it? | Student or registrar |
| What information is required? | Student ID and course code |
| What must already exist? | Student and course |
| What changes? | A new enrollment is created |
| What is returned? | Enrollment confirmation |
| What could fail? | Duplicate enrollment, full course, missing student |

### Write the successful flow

```text
Receive student ID and course code
               │
               ▼
        Find the student
               │
               ▼
         Find the course
               │
               ▼
       Check enrollment rules
               │
               ▼
        Save enrollment
               │
               ▼
       Return confirmation
```

### Write the alternative flows

```text
Student missing       ---> 404
Course missing        ---> 404
Already enrolled      ---> 409
Course full           ---> 409
Invalid input         ---> 400
Unauthorized action   ---> 403
```

Now you understand what the feature needs to accomplish.

## Step 6. Define business rules

Business rules are conditions your system must enforce.

For example:

```text
ENROLLMENT RULES

BR-001  The student must exist.
BR-002  The course must exist.
BR-003  A student cannot enroll twice in the same offering.
BR-004  Enrollment cannot exceed course capacity.
BR-005  Enrollment must occur within the registration period.
```

These rules are illustrative. You would confirm them with the business.

Later, each business rule should translate into implementation logic and corresponding tests.

---

# PHASE 5 — Design the domain and database

This is where database design enters the development process.

## Step 7. Identify domain entities

Look at your requirements and identify the important business objects.

```text
Student
Course
Enrollment
Instructor
Department
Semester
Assessment
Grade
Transcript
Payment
```

For each object, ask:

- What uniquely identifies it?
- What information does it contain?
- What operations are allowed?
- What rules must it enforce?
- How does it relate to other objects?
- What is its lifecycle?

For example:

```text
Student
├── id
├── studentNumber
├── name
├── email
└── status
```

## Step 8. Draw the Entity Relationship Diagram

Before writing detailed SQL, understand the relationships.

```text
                         DEPARTMENTS
                              │
                  ┌───────────┴───────────┐
                  ▼                       ▼
              STUDENTS                 COURSES
                  │                       │
                  │                       ▼
                  │                COURSE_OFFERINGS
                  │                       │
                  └──────────┬────────────┘
                             ▼
                        ENROLLMENTS
                             │
                             ▼
                          GRADES


              STUDENTS
                  │
        ┌─────────┴──────────┐
        ▼                    ▼
 TRANSCRIPT_REQUESTS      PAYMENTS
```

This is an illustrative expanded database model for a future TMS.

## Step 9. Design the physical database

Now decide the details.

- Table names.
- Column names.
- Data types.
- Primary keys.
- Foreign keys.
- Unique constraints.
- Check constraints.
- Indexes.
- Transactions.
- Historical records.
- Deletion policies.

For example:

```sql
CREATE TABLE enrollments (

    id BIGINT GENERATED ALWAYS AS IDENTITY
        PRIMARY KEY,

    student_id BIGINT NOT NULL,

    course_offering_id BIGINT NOT NULL,

    enrolled_at TIMESTAMPTZ NOT NULL,

    FOREIGN KEY (student_id)
        REFERENCES students(id),

    FOREIGN KEY (course_offering_id)
        REFERENCES course_offerings(id),

    UNIQUE (student_id, course_offering_id)
);
```

The unique constraint protects the business rule that prevents duplicate enrollment.

You should also consider concurrency. Two students may attempt to claim the last available seat simultaneously, so capacity enforcement needs appropriate transaction and locking behavior.

### When do you actually create the tables?

Design the major relationships early. Create detailed tables through migrations as you implement each feature.

```text
Student feature      ---> Student migration
Course feature       ---> Course migration
Enrollment feature   ---> Enrollment migration
Transcript feature   ---> Transcript migration
```

**Deliverable**

```text
docs/
├── requirements.md
├── roadmap.md
├── modules.md
├── business-rules.md
├── domain-model.md
└── database-design.md
```

---

# PHASE 6 — Design the system architecture

## Step 10. Choose the overall architecture

For someone building a system like your TMS, I would generally begin with a **modular monolith**.

```text
          ┌────────────────────────┐
          │       Frontend         │
          │    Angular / React     │
          └────────────┬───────────┘
                       │ HTTP
                       ▼
          ┌────────────────────────┐
          │      Spring Boot       │
          │                        │
          │  ┌──────────────────┐  │
          │  │ Student Module   │  │
          │  ├──────────────────┤  │
          │  │ Course Module    │  │
          │  ├──────────────────┤  │
          │  │ Enrollment       │  │
          │  ├──────────────────┤  │
          │  │ Transcript       │  │
          │  ├──────────────────┤  │
          │  │ Payment          │  │
          │  └──────────────────┘  │
          └────────────┬───────────┘
                       │
                       ▼
                 PostgreSQL
```

A modular monolith gives you separate business responsibilities within one deployable application.

You can introduce additional services when independent deployment, scaling or operational requirements justify them.

## Step 11. Design the internal architecture

Your current TMS already demonstrates a useful internal architecture.

```text
┌─────────────────────────────────────┐
│              tms-api                │
│                                     │
│ Controllers                         │
│ HTTP Requests and Responses         │
│ Exception Handlers                  │
│ Interceptors                        │
└──────────────────┬──────────────────┘
                   │
                   ▼
┌─────────────────────────────────────┐
│          tms-application            │
│                                     │
│ Commands and Queries                │
│ Handlers                            │
│ Application Services                │
│ Ports and Interfaces                │
└──────────────────┬──────────────────┘
                   │
                   ▼
┌─────────────────────────────────────┐
│             tms-domain              │
│                                     │
│ Entities                            │
│ Value Objects                       │
│ Domain Rules                        │
└─────────────────────────────────────┘

┌─────────────────────────────────────┐
│         tms-infrastructure          │
│                                     │
│ JPA Repositories                    │
│ Database Adapters                   │
│ Background Workers                  │
│ External Services                   │
│ Implements application ports        │
└─────────────────────────────────────┘
```

Both forms of organization matter.

- **Business modules** separate students, enrollment, payments and transcripts.
- **Architectural layers** separate HTTP, business logic and infrastructure responsibilities.

You can combine them in the same system.

---

# PHASE 7 — Design the contracts

## Step 12. Design API endpoints

Before implementing a feature, define how the frontend and backend will communicate.

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/students` | Register student |
| GET | `/api/students/{id}` | Retrieve student |
| POST | `/api/courses` | Create course |
| POST | `/api/v2/enrollments` | Enroll student |
| GET | `/api/v2/enrollments/{id}/schedule` | Retrieve schedule |
| POST | `/api/v2/transcripts` | Request transcript |
| GET | `/api/v2/transcripts/{id}/status` | Check progress |

These are examples of how you might organize the system's API.

For each endpoint, define:

- Request body.
- Response body.
- HTTP status codes.
- Validation rules.
- Authentication and authorization.
- Error responses.
- Pagination requirements.
- Retry behavior.

## Step 13. Design the user interface flow

Even when you are primarily a backend developer, understanding the user's journey helps you design better APIs.

For example:

```text
Login
  │
  ▼
Dashboard
  │
  ├── Student Management
  │      ├── Student List
  │      ├── Register Student
  │      └── Student Details
  │
  ├── Course Management
  │      ├── Course List
  │      └── Create Course
  │
  └── Enrollment
         ├── Select Student
         ├── Select Course
         ├── Confirm Enrollment
         └── View Schedule
```

The UI and API can now be developed against agreed contracts.

---

# PHASE 8 — Choose technologies and establish the foundation

## Step 14. Select your technology stack

For your current learning direction, a reasonable stack would be:

| Concern | Technology |
|---|---|
| Programming language | Java |
| Backend | Spring Boot |
| Frontend | Angular or React |
| Database | PostgreSQL |
| ORM | Spring Data JPA |
| Database migrations | Flyway |
| Authentication | Spring Security |
| API documentation | OpenAPI |
| Testing | JUnit, Mockito, MockMvc |
| Integration testing | Testcontainers |
| Build | Maven |
| Containerization | Docker |
| CI/CD | GitHub Actions |
| Monitoring | Spring Boot Actuator |

Introduce Redis, RabbitMQ, Kafka and other infrastructure when your requirements call for those capabilities.

## Step 15. Create the project foundation

Before implementing many features, establish the shared foundations you need.

```text
Project Foundation
│
├── Git repository
├── Maven modules
├── Database connection
├── Flyway configuration
├── Environment configuration
├── Authentication
├── Authorization
├── Exception handling
├── Validation
├── Logging
├── API documentation
├── Testing configuration
└── CI pipeline
```

A small working endpoint connected to a real database is a useful early milestone. It proves that your application, infrastructure and build process work together.

---

# PHASE 9 — Build one feature at a time

## Step 16. Use vertical slice development

This is the development approach I particularly recommend for you.

Complete one small business capability through all necessary layers before moving to the next.

```text
                 FEATURE 1   FEATURE 2   FEATURE 3
                  Student     Course     Enrollment
                     │           │           │
Frontend             ●           ●           ●
                     │           │           │
Controller           ●           ●           ●
                     │           │           │
Application          ●           ●           ●
                     │           │           │
Domain               ●           ●           ●
                     │           │           │
Infrastructure       ●           ●           ●
                     │           │           │
Database             ●           ●           ●
                     │           │           │
Tests                ●           ●           ●
                     │           │           │
                  Complete    Complete    Complete
```

This gives you usable, testable progress throughout development.

# 2. The exact workflow for implementing any feature

Once you reach implementation, repeat the following checklist for each use case.

Let's use **Register Student** as an example.

### Task 1 — Define the requirement

```text
A registrar can register a student using
a unique student number and a valid name.
```

### Task 2 — Define acceptance criteria

```text
Given valid student information
When the registrar submits the request
Then the student is saved and HTTP 201 is returned.

Given an existing student number
When another registration is submitted
Then HTTP 409 is returned.
```

### Task 3 — Design the data

```text
Student
├── id
├── studentNumber
├── name
├── email
└── createdAt
```

### Task 4 — Create the migration

```text
V1__create_students.sql
```

Use the next available migration version in an existing project.

### Task 5 — Create the domain entity

```java
public class Student {

    private Long id;
    private String studentNumber;
    private String name;
    private String email;
}
```

### Task 6 — Define the application port

```java
public interface StudentRegistry {

    boolean existsByStudentNumber(String number);

    Student save(Student student);
}
```

### Task 7 — Create the application command

```java
public record RegisterStudentCommand(

    @NotBlank String studentNumber,

    @NotBlank String name,

    @NotBlank @Email String email) {
}
```

### Task 8 — Implement the handler

```text
Validate student information
           │
           ▼
Check duplicate student number
           │
           ▼
Create Student
           │
           ▼
Save Student
           │
           ▼
Return registration result
```

### Task 9 — Implement the infrastructure

```text
StudentRepository.java
JpaStudentRegistry.java
```

### Task 10 — Implement the controller

```text
POST /api/students
```

### Task 11 — Write and run tests

```text
✓ Valid registration
✓ Duplicate registration
✓ Missing name
✓ Invalid email
✓ Unauthorized registration
✓ Database constraints
```

You can write these tests alongside the implementation or before it.

### Task 12 — Connect the frontend

```text
Registration Form
       │
       ▼
    Angular Service
       │
       ▼
    REST API
       │
       ▼
    PostgreSQL
```

### Task 13 — Review, document and commit

Now you have completed one manageable piece of the larger system.

Repeat the same approach for the next use case.

---

# PHASE 10 — Handle advanced engineering concerns

As your system grows, you will encounter more complex problems.

Your recent TMS lessons cover many of these.

| Problem | Engineering solution |
|---|---|
| Repeated validation | Bean Validation and validation aspects |
| Repeated logging | AOP and interceptors |
| Inconsistent errors | Global exception handling |
| Duplicate requests | Idempotency |
| Concurrent updates | Optimistic or pessimistic locking |
| Expensive processing | Background workers |
| Too much incoming traffic | Rate limiting |
| Too many simultaneous operations | Concurrency control |
| Frequently accessed data | Caching |
| Database schema changes | Flyway |
| External service failures | Timeouts and appropriate retries |
| Reliable event delivery | Transactional outbox |
| Tracking application health | Metrics and monitoring |
| Breaking API changes | API versioning |

Learn to recognize the problem that motivates each technique.

For example, your Transcript feature evolved naturally through these concerns.

```text
PDF generation takes too long
              │
              ▼
     Background processing
              │
              ▼
    Need to hold pending jobs
              │
              ▼
            Queue
              │
              ▼
    Need to track progress
              │
              ▼
         Status Store
              │
              ▼
     Users repeat requests
              │
              ▼
         Idempotency
              │
              ▼
       Queue becomes full
              │
              ▼
         Backpressure
              │
              ▼
    Server restarts lose jobs
              │
              ▼
      Durable persistence
```

This is how architecture evolves from business and operational requirements.

---

# PHASE 11 — Testing, deployment and maintenance

## Step 17. Establish your testing strategy

```text
                    /\
                   /  \
                  / E2E\
                 /------\
                /        \
               /Integration\
              /------------\
             /              \
            /   Unit Tests   \
           /__________________\
```

| Test category | What it verifies |
|---|---|
| Unit tests | Individual business rules |
| Repository tests | Database operations and constraints |
| Integration tests | Multiple components working together |
| API tests | HTTP contracts |
| End-to-end tests | Complete user journeys |
| Performance tests | Behavior under load |
| Recovery tests | Behavior after failures and restarts |

Testing happens throughout development.

## Step 18. Automate deployment

```text
Developer
    │
    ▼
 Git Commit
    │
    ▼
 CI Pipeline
    │
    ├── Compile
    ├── Run tests
    ├── Code quality checks
    └── Build application image
    │
    ▼
 Staging Environment
    │
    ▼
 Verification
    │
    ▼
 Production
```

## Step 19. Monitor and improve

After deployment, observe the system.

For example:

- How long do requests take?
- Which endpoints fail frequently?
- Which database queries are slow?
- How many transcript jobs are waiting?
- How many jobs are failing?
- Is memory usage increasing?
- Can the system recover from a database outage?
- Can backups actually be restored?

Feed your findings into the next development cycle.

---

# 3. How to organize everything so you don't forget

For a serious project, I recommend maintaining a small engineering documentation folder alongside the code.

```text
my-project/
│
├── docs/
│   │
│   ├── 01-business-requirements.md
│   ├── 02-project-scope.md
│   ├── 03-system-modules.md
│   ├── 04-business-rules.md
│   ├── 05-domain-model.md
│   ├── 06-database-design.md
│   ├── 07-system-architecture.md
│   ├── 08-api-design.md
│   ├── 09-testing-strategy.md
│   ├── 10-deployment.md
│   │
│   ├── features/
│   │   ├── students.md
│   │   ├── courses.md
│   │   ├── enrollment.md
│   │   ├── transcripts.md
│   │   └── payments.md
│   │
│   └── decisions/
│       ├── ADR-001-modular-monolith.md
│       ├── ADR-002-postgresql.md
│       └── ADR-003-background-processing.md
│
├── backend/
├── frontend/
├── infrastructure/
└── README.md
```

**ADR** stands for Architecture Decision Record.

For example:

```markdown
# ADR-003: Background Transcript Processing

## Problem

Transcript generation takes several seconds.

## Decision

Use a bounded queue and a background worker.

## Reasons

- Reduce HTTP request waiting time.
- Limit pending work.
- Allow clients to track progress.

## Consequences

- Progress must be stored.
- Queue rejection must be handled.
- Restart recovery requires durable storage.
```

Six months later, you can understand why you made a particular decision.

---

# 4. How I would manage your TMS project

I would organize development into milestones.

| Milestone | What to build | Concepts to master |
|---|---|---|
| 1 | Requirements and ERD | System analysis |
| 2 | Project foundation | Architecture and configuration |
| 3 | Student management | CRUD and persistence |
| 4 | Course management | Validation and constraints |
| 5 | Enrollment | Relationships and transactions |
| 6 | Assessments and grades | Business rules |
| 7 | Authentication and permissions | Identity and authorization |
| 8 | Filtering and reporting | Queries and pagination |
| 9 | Concurrent enrollment | Locking and consistency |
| 10 | Transcript generation | Asynchronous processing |
| 11 | Persistent background jobs | Reliability and recovery |
| 12 | Caching | Performance |
| 13 | Rate limiting | Resource protection |
| 14 | Notifications | Event-driven processing |
| 15 | Monitoring | Observability |
| 16 | Automated deployment | DevOps |

For a learning project, this progression allows you to introduce concepts gradually. For a real deployment, establish the required security controls before exposing functionality to users.

---

# 5. The most important engineering skill

Learn to break work down using this hierarchy.

```text
SYSTEM
  │
  └── MODULE
        │
        └── FEATURE
              │
              └── USE CASE
                    │
                    └── TASK
                          │
                          └── CLASS
                                │
                                └── METHOD
```

For example:

```text
Training Management System
│
└── Academic Management
    │
    └── Transcript Feature
        │
        └── Request Transcript
            │
            ├── Validate student
            ├── Create status
            ├── Check duplicate
            ├── Submit job
            ├── Handle rejection
            └── Return response
```

When you sit down to code, you might only be working on this single task:

```text
[ ] Implement duplicate request detection.
```

That is manageable.

Once complete, move to the next task.

# 6. Your reusable master checklist

Whenever you start a new software system, use this checklist.

```text
PROJECT PLANNING
[ ] Understand the business
[ ] Identify users
[ ] Define requirements
[ ] Establish scope
[ ] Prioritize features
[ ] Identify dependencies

SYSTEM DESIGN
[ ] Identify modules
[ ] Define use cases
[ ] Define business rules
[ ] Draw workflows
[ ] Design domain model
[ ] Design database
[ ] Choose architecture
[ ] Design API contracts
[ ] Design user journeys
[ ] Select technologies

PROJECT FOUNDATION
[ ] Initialize repository
[ ] Configure application
[ ] Configure database
[ ] Configure migrations
[ ] Configure security
[ ] Configure testing
[ ] Configure CI

REPEAT FOR EACH FEATURE
[ ] Define acceptance criteria
[ ] Design data changes
[ ] Create migration
[ ] Implement domain rules
[ ] Define application contracts
[ ] Implement application logic
[ ] Implement infrastructure
[ ] Implement endpoints
[ ] Write and run tests
[ ] Integrate frontend
[ ] Review and document
[ ] Commit changes

RELEASE
[ ] Integration testing
[ ] Security verification
[ ] Performance testing
[ ] Backup and recovery verification
[ ] Deployment
[ ] Monitoring
[ ] Feedback
```

---

## My advice for you personally

You are reaching the stage where learning additional Java syntax alone will give you diminishing returns.

I would now prioritize these subjects alongside your Spring Boot development.

1. **Software requirements analysis**
2. **Domain modeling**
3. **Database design and SQL**
4. **Object-oriented design and SOLID**
5. **Software architecture**
6. **Design patterns**
7. **Transactions and concurrency**
8. **System design**
9. **Testing strategies**
10. **Deployment and distributed systems**

Your current TMS project is a good environment for practicing all ten.

The principle I want you to carry forward is:

> **Think broadly, design at the appropriate level of detail, implement in small pieces, and verify continuously.**

You should be able to explain the entire system on one page, explain a feature on another page, and implement one small responsibility at a time. That is how you make an enormous system manageable.
