# Training Management System (TMS)

TMS is a Spring Boot REST API for training centers. Registrars can look up students, manage courses, and reserve seats. Each enrollment appears on the student's schedule, the course roster, and the registrar's enrollment report.

[Quick start](#quick-start) · [Try an enrollment](#try-an-enrollment) · [API examples](tms/requests/) · [Roadmap](tms/docs/roadmap.md)

## Features

- **Students** — Look up students by ID, update profiles with version checks, and archive records.
- **Courses** — Browse a paginated catalog, look up courses by code, and manage seat limits.
- **Enrollment** — Reserve a seat and get a specific error for a duplicate booking or a full course.
- **Reports** — View enrollment counts, average GPA by course, and students without enrollments.
- **Transcript demo** — Submit a background job, check its status, and download a sample text file. Jobs are stored in memory and disappear on restart.

To explore the interface without running the API, download the [registrar prototype](tms/docs/registrar-prototype.html) and open it in a browser. It uses its own sample data.

## Quick start

Install **JDK 25** and **PostgreSQL**. The project includes the Maven Wrapper. Use sample data for local development. Most endpoints currently allow anonymous access.

### 1. Clone the repository

```sh
git clone https://github.com/beka-tech/TmsFullstack-.git
cd TmsFullstack-/tms
```

### 2. Configure PostgreSQL

Run this SQL in PostgreSQL using a role that can create databases.

```sql
CREATE DATABASE tms;
```

Create a file named `.env` beside `mvnw` in the `tms/` directory. Replace the username and password with your local database credentials. The database user needs permission to create tables.

```dotenv
TMS_DB_URL=jdbc:postgresql://localhost:5432/tms
TMS_DB_USERNAME=postgres
TMS_DB_PASSWORD=your_local_password
```

Keep `.env` private. The [optional API keys](tms/.env.example) select rate limits. You can run the example below without a key.

### 3. Build and run

Run both commands from `tms/` so the application can read `.env`.

**Windows PowerShell**

```powershell
.\mvnw.cmd clean package
java -jar tms-api/target/tms-api-1.0.0.jar
```

**macOS, Linux, or Git Bash**

```sh
sh ./mvnw clean package
java -jar tms-api/target/tms-api-1.0.0.jar
```

The build runs the tests against H2. On first startup, Flyway creates the PostgreSQL schema and the development seeders add 5 students, 25 courses, and 4 enrollments to an empty database.

Open the [health check](http://localhost:8080/actuator/health) and look for `UP`. Explore the endpoints in [Scalar](http://localhost:8080/docs).

## Try an enrollment

The [Capstone Showcase Seminar](http://localhost:8080/api/v2/courses/SEM-101) (`SEM-101`) starts with two open seats. Here's how to book one and check what happens if you submit the same request twice.

1. Open the [student list](http://localhost:8080/api/students?page=1) and find Abeba Tesfaye's ID.
2. In [Scalar](http://localhost:8080/docs), select `POST /api/v2/enrollments`. Send this JSON, replacing `1` if Abeba has a different ID.

```json
{
  "studentId": 1,
  "courseCode": "SEM-101"
}
```

Expect **`201 Created`**. Follow the `Location` response header to see `SEM-101` on her schedule. Repeat the request to get **`409 Conflict`** with `already_enrolled`. The second seat stays available.

## Project structure

The [Maven project](tms/pom.xml) uses Spring Boot 4.1.2 and four modules.

| Module | Responsibility |
| --- | --- |
| [tms-api](tms/tms-api/) | REST controllers, validation, rate limits, and OpenAPI documentation |
| [tms-application](tms/tms-application/) | Use cases, command and query handlers, and interfaces for storage |
| [tms-domain](tms/tms-domain/) | Entities and relationships for students, courses, and enrollments |
| [tms-infrastructure](tms/tms-infrastructure/) | Spring Data JPA, Flyway migrations, Caffeine caching, and background jobs |

See the [developer guide](tms/Docs.md) for the package layout and the [use cases](tms/docs/tms-use-cases.md) for more workflows.
