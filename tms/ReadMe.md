TMS PROJECT - COMMAND CHEATSHEET
Spring Boot | Maven | Git
===========================================================================================

Start with the [TMS project design, stages 02–09](docs/roadmap.md) for the release plan, business rules, data model and API contracts. [Try the registrar prototype](docs/registrar-prototype.html) locally with sample data.

See [the architecture and developer guide](Docs.md) for the API package layout and how to add an endpoint.

Run from the TMS project root.
./mvnw = Git Bash; .\mvnw.cmd = Windows CMD / PowerShell.

1.  BUILD & INSTALL

## Goal Command

Clean install, skip tests ./mvnw -q clean install -DskipTests
Clean install, all modules ./mvnw clean install
Build API and dependencies ./mvnw -pl tms-api -am clean install
Build API and dependencies (Windows) .\mvnw.cmd -pl tms-api -am clean install

2.  COMPILE MODULES

## Goal Command

Compile Domain ./mvnw -q -pl tms-domain compile
Compile API ./mvnw -q -pl tms-api compile
Compile API and dependencies ./mvnw -pl tms-api -am compile

3.  RUN APPLICATION

## Environment Command

Git Bash ./mvnw -pl tms-api spring-boot:run
Windows CMD / PowerShell .\mvnw.cmd -pl tms-api spring-boot:run

### Transcript API keys in Git Bash

On a fresh checkout, copy `.env.example` to `.env` in `tms/` and fill in the
two different API keys. Store each raw value without quotes or a header prefix.
Keep `.env` private and use LF line endings.

From `tms/`, run this once in each Git Bash terminal, including the one that
starts Maven. The file builds the full paid header in `KEY`.

```bash
source .env && export KEY TMS_PAID_API_KEY TMS_FREE_API_KEY
```

Spring also reads `.env` when its working directory is `tms/`. Restart the API
after changing keys. A blank key leaves that tier disabled.

```bash
curl -i -H "$KEY" http://localhost:8080/api/v2/courses
curl -i -H "$KEY" -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: transcript-lab-001' \
  -d '{"studentId":1}' http://localhost:8080/api/v2/transcripts
```

The API key selects a rate limit. The idempotency key identifies one transcript
request and its retries. When the background worker is available, use the same
`-H "$KEY"` when polling the returned `Location`.

4.  GIT - PUSH BRANCH

## Goal Command

Push a named branch git push -u origin feature/your-branch-name
Push the current branch git push -u origin HEAD

5.  TROUBLESHOOTING & VERIFICATION

## Problem Command

Stale compiled classes ./mvnw -pl tms-api -am clean install
Outdated module artifacts ./mvnw clean install
Missing packages after refactoring ./mvnw -pl tms-api -am clean compile
Need a fast build ./mvnw -q clean install -DskipTests
Need detailed error information ./mvnw clean install -e
Need deep Maven debugging ./mvnw clean install -X
Final verification before pushing ./mvnw clean verify

6.  COMMAND FLAGS & GOALS

## Flag / Goal Meaning

-q Quiet mode (less Maven output)
-pl Select specific project modules
-am Also build required reactor modules
-e Show detailed error information
-X Enable Maven debug output
clean Remove previous build outputs
compile Compile main source code
install Install artifacts into the local repository
verify Run build checks through the verify phase
-DskipTests Skip test execution, not test compilation
spring-boot:run Start the Spring Boot application
-u Set upstream tracking in Git
HEAD Current checked-out commit or branch reference

Note: Rebuilding can resolve stale artifacts, but missing packages may also
require correcting imports, module dependencies, or package declarations.

./mvnw -q clean install -DskipTests
