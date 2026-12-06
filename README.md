# EcoSignal

EcoSignal is an academic Java application for reporting environmental observations and coordinating incident response. It demonstrates a distributed client/server workflow using a Swing desktop client, Java RMI, JNDI naming, PostgreSQL persistence, and JMS messaging through an Apache ActiveMQ broker.

The project is a learning and demonstration system, not a production-ready public reporting service.

## Objectives

- Record environmental observations with a category, coordinates, description, and reporting user ID.
- Group observations under incidents and coordinate organizational interventions.
- Demonstrate remote service calls, database persistence, and asynchronous message delivery.
- Model intervention evidence submission and analyst review.

## Capabilities

- **Observations:** submit an observation and retrieve observations by user. The desktop form defaults to user ID `1`.
- **Incidents:** create incidents and associate matching-category, previously unassociated observations.
- **Interventions:** create an intervention for an incident and organization, assign an eligible organization field-agent membership, and update its status.
- **Evidence:** submit evidence metadata for an intervention and approve or reject pending evidence.
- **Messaging:** publish a JMS text message when an observation is submitted. The included consumer prints received events; it does not create incidents.

The intervention lifecycle represented in the domain is:

```text
CREATED -> ASSIGNED -> IN_PROGRESS -> PENDING_VERIFICATION -> VERIFIED
                                      \-> REJECTED -> IN_PROGRESS
```

Cancellation is also allowed from `CREATED` and `IN_PROGRESS`. Approval verifies the intervention; rejection returns it to `IN_PROGRESS`.

## Architecture

The desktop client looks up remote service stubs through JNDI and the RMI registry. RMI implementations delegate to services, which use JDBC repositories for PostgreSQL operations. Observation submission also publishes to a JMS queue. The standalone consumer receives those events and logs them.

```mermaid
flowchart LR
    subgraph Client["Desktop client process"]
        Swing["Swing UI"]
    end

    subgraph Server["EcoSignal server process"]
        Registry["RMI registry / JNDI naming<br/>localhost:1099"]
        Remote["RMI service implementations<br/>ports 1100-1103"]
        subgraph ServiceLayer["Service layer"]
            CoreServices["Incident, intervention,<br/>and evidence services"]
            ObservationService["ObservationService"]
        end
        Repositories["JDBC repositories"]
    end

    Database[("PostgreSQL<br/>localhost:5432")]
    Publisher["ObservationEventPublisher"]
    Broker["Apache ActiveMQ broker<br/>tcp://localhost:61616"]
    Consumer["ObservationEventConsumer<br/>separate process; logs messages"]
    Corba["Separate CORBA reference code<br/>corba-reference/"]

    Swing -->|"JNDI lookup"| Registry
    Registry -->|"RMI stubs"| Swing
    Swing -->|"RMI calls"| Remote
    Remote --> CoreServices
    Remote --> ObservationService
    CoreServices --> Repositories
    ObservationService --> Repositories
    Repositories -->|"JDBC"| Database
    ObservationService --> Publisher
    Publisher -->|"JMS TextMessage<br/>queue: observation.events"| Broker
    Broker -->|"JMS delivery"| Consumer
```

The CORBA reference code is separate from the main Maven application. Incident creation and observation association are performed through the incident UI and service; the JMS consumer does not automate that workflow.

## Technologies

| Technology | Version in project | Purpose |
|---|---:|---|
| Java | 25 source and target | Application language and runtime APIs |
| Maven | Not pinned; no Maven wrapper is included | Build and dependency management |
| PostgreSQL | Server version not specified | Relational database |
| PostgreSQL JDBC driver | 42.7.7 | JDBC connectivity |
| Java RMI | JDK-provided | Remote service calls |
| JNDI RMI registry provider | JDK-provided | Remote service naming and lookup |
| ActiveMQ client | 5.18.7 | JMS producer/consumer client |
| JMS API | Provided through project dependencies | Queue-based messaging |
| dotenv-java | 3.2.0 | Reads local `.env` settings |
| Swing | JDK-provided | Desktop interface |
| JUnit Jupiter | 5.11.4 | Unit and integration tests |
| Maven Exec plugin | 3.5.0 | Launches application main classes |
| Maven Surefire plugin | 3.5.2 | Runs tests |
| CORBA | Separate reference code; not configured as a Maven module | Standalone IDL/reference exercise |

PostgreSQL server and Apache ActiveMQ broker versions are not pinned by this project. The broker address and the RMI registry/object ports are hard-coded in the source.

## Project structure

```text
.
├── database/
│   ├── schema.sql
│   └── demo-data.sql
├── corba-reference/
│   ├── ReferenceService.idl
│   ├── src/
│   └── generated/
├── src/
│   ├── main/java/ecosignal/
│   │   ├── desktop/       Swing application and panels
│   │   ├── domain/        Entities, roles, and status rules
│   │   ├── messaging/    ActiveMQ/JMS publisher and consumer
│   │   ├── persistence/  Database connection and JDBC repositories
│   │   ├── rmi/          Remote interfaces, implementations, naming, server
│   │   └── service/      Application and workflow logic
│   └── test/java/ecosignal/
│       ├── domain/
│       ├── persistence/
│       ├── rmi/
│       └── service/
├── .env.example
└── pom.xml
```

The root `pom.xml` defines a single Maven project (`org.cabinet:EcoSignal:1.0-SNAPSHOT`). The CORBA reference tree is not included in that Maven build.

## Prerequisites

- JDK 25.
- Maven installed and available as `mvn`; the repository does not include `mvnw`.
- PostgreSQL server and command-line clients (`createdb` and `psql`).
- An Apache ActiveMQ broker reachable at `tcp://localhost:61616` for observation submission and message consumption.

The project does not include a broker startup script, Docker Compose file, or broker installation. Start the broker using the instructions for your chosen installation. PostgreSQL and the broker must be running separately from the Java processes.

## Configure the database

From the repository root, create a local environment file from the template:

```powershell
Copy-Item .env.example .env
```

Edit `.env` locally and provide values for:

- `DB_URL`: JDBC URL for the database, for example the template's local `ecosignal` database URL.
- `DB_USERNAME`: PostgreSQL user used by the application.
- `DB_PASSWORD`: that user's password.

The real `.env` is ignored by Git and must remain untracked. Do not put credentials in source files or commit them. `.env.example` contains placeholders only.

Create a fresh application database and apply its schema and fictional demo records:

```powershell
createdb -U "<database_admin_role>" ecosignal
psql -U "<database_owner_role>" -d ecosignal -f database/schema.sql
psql -U "<database_owner_role>" -d ecosignal -f database/demo-data.sql
```

Replace the role placeholders with PostgreSQL role names before running the commands. The database-creation role must be allowed to create the database, and the role applying the schema and seed script must have the necessary database and schema privileges. The role configured as `DB_USERNAME` must be able to connect to the initialized database and have the privileges the application needs to read and write its tables. These commands do not assume a particular local authentication method; configure PostgreSQL authentication separately.

The schema script is intended for an empty database. Run `demo-data.sql` once, immediately after the schema; its generated demo user IDs assume an empty `users` table.

## Run the application

Ensure PostgreSQL is running, `.env` points to the database you initialized, and the Apache ActiveMQ broker is available before submitting observations. Run these commands from the repository root in separate PowerShell terminals.

Start the RMI server (it creates the registry on port `1099` and binds remote objects on ports `1100`–`1103`):

```powershell
mvn exec:java "-Dexec.mainClass=ecosignal.rmi.EcoSignalServer"
```

Start the Swing desktop client:

```powershell
mvn exec:java "-Dexec.mainClass=ecosignal.desktop.ObservationClientApp"
```

To observe JMS events in a console, start the included consumer in another terminal before submitting observations:

```powershell
mvn exec:java "-Dexec.mainClass=ecosignal.messaging.ObservationEventConsumer"
```

The broker URL is fixed in the messaging source. The client looks up services on `localhost:1099`; the server and remote-object ports are also fixed in source and must be available.

## Demonstration workflow

1. Use the seeded demo observer (the desktop form defaults to user ID `1`) to submit an observation.
2. Confirm that it is stored in PostgreSQL and, if the consumer is running, that the JMS event appears in the consumer console.
3. In the **Incidents** tab, create an incident with the same category as the observation, then select both and associate them.
4. In the **Interventions** tab, create an intervention for that incident and the demo organization. Assign the seeded user with an active `FIELD_AGENT` organization membership.
5. Progress the intervention through `IN_PROGRESS` and `PENDING_VERIFICATION`.
6. In the **Evidence** tab, submit a description and file URL metadata as the assigned agent. Review the pending evidence using a demo analyst ID. Approval verifies the intervention; rejection returns it to `IN_PROGRESS`.

The demo field agent has the platform-level role `OBSERVER` and a separate organization membership role `FIELD_AGENT`; these are distinct fields in the data model.

## Tests

Run the Maven test suite with:

```powershell
mvn test
```

The suite includes unit tests and PostgreSQL/RMI integration tests. Integration tests create and delete records and contain a guard that refuses database writes unless `current_database()` is exactly `ecosignal_validation`. To run them:

1. Create a separate, disposable `ecosignal_validation` database.
2. Apply `database/schema.sql` and `database/demo-data.sql` to it.
3. Set `DB_URL` in the local `.env` to `jdbc:postgresql://localhost:5432/ecosignal_validation` for the test run. Keep credentials local.
4. Ensure the RMI object ports `1100`–`1103` are free; RMI integration tests export service objects on these fixed ports.

Do not point integration tests at a personal, shared, or production database. The guard checks the database name, not whether the data is disposable. Some tests depend on the seeded demo users and organization.

## Limitations and scope

- **No authentication:** the application has no login flow or verified remote caller identity. User, agent, and reviewer IDs are supplied by the client; membership checks are application-level authorization checks based on those IDs.
- **Evidence files are not uploaded:** evidence stores a description and file URL metadata only.
- **Incident lifecycle is separate:** verifying an intervention does not automatically resolve its incident.
- **Messaging delivery is not exactly-once:** observation persistence and JMS publication are separate operations; there is no outbox or deduplication mechanism. The included consumer only prints messages.
- **CORBA is separate:** `corba-reference/` contains IDL and reference/generated code but is not integrated into the main Maven application.
- **No UDP feature is implemented in the main application.**
- **Not production-ready:** authentication, deployment hardening, broker/database configuration management, and failure recovery require further work.

## Academic project

EcoSignal is an academic demonstration of application layering and distributed-system technologies. Demo identities and seed records are fictional and intended only for local development and controlled testing.
