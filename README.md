# Health Data MCP Server

Read-only retrieval of **synthetic** healthcare data through MCP.
Design: [PROPOSED_ARCHITECTURE.md](PROPOSED_ARCHITECTURE.md).

Current stage: milestone 3 (project setup). There are no tables or MCP tools yet.

## Requirements

- JDK 21 (with SDKMAN: `sdk env`, which reads `.sdkmanrc`)
- Docker

Maven is provided by the wrapper (`./mvnw`).

## First run

Run all commands from the project root.

```sh
cp -n .env.example .env     # then set a local password in .env
sdk env                     # select Java 21
docker compose up -d --wait # start PostgreSQL 18 on localhost:5434
./mvnw verify               # build and test (tests start their own database)
./mvnw spring-boot:run      # connects, logs the database version, then exits
```

## Stop

```sh
docker compose down         # keeps the data
docker compose down -v      # deletes the local database volume
```

Changing the database password in `.env` after the first start has no effect on an existing volume.

## Maven settings

`.mvn/settings.xml` replaces your user-level Maven settings for this project, so dependencies come from Maven Central.
