
# Spring template
<p>
    <div style="text-align: center;">
        <img src="https://sectioninformatique.ch/wp-content/uploads/2021/09/Logo_Orif__70.jpg" width=40% height=40% alt="Orif logo"></a>
        <img src="src/main/resources/static/images/spring_boot.svg" width="271" height="70" alt="Spring Boot logo">
    </div>
</p>

Template to start developing a new REST API application with Spring Boot.

## Documentation

| Document | Scope |
| -------- | ----- |
| **This README** | Setup, Docker, Maven, OAuth2 overview |
| [../docs/process-documentation.md](../docs/process-documentation.md) | Application architecture, modules, security, database, `spring-auth` integration |
| [../docs/api-documentation-generation.md](../docs/api-documentation-generation.md) | Spring REST Docs pipeline (snippets, Asciidoctor, maintenance) |
| [../docs/index.html](../docs/index.html) | Generated API reference (endpoints, request/response examples) |
| [../docs/process/](../docs/process/) | Draw.io diagrams for the REST Docs pipeline (`restdocs-pipeline.drawio`, `restdocs-generation.drawio`) |

# Table of Contents
- [Spring template](#spring-template)
- [Documentation](#documentation)
- [Table of Contents](#table-of-contents)
  - [Getting Started](#getting-started)
    - [Prerequisites](#prerequisites)
    - [Environment variables and application properties](#environment-variables-and-application-properties)
  - [Docker](#docker)
    - [Run dev environment using docker](#run-dev-environment-using-docker)
    - [Run test environment using docker](#run-test-environment-using-docker)
    - [Do actions from within Docker (CLI)](#do-actions-from-within-docker-cli)
  - [Database schema (Flyway)](#database-schema-flyway)
    - [Existing database](#existing-database)
  - [Production deployment (Jelastic)](#production-deployment-jelastic)
    - [spring-auth on the same Jelastic platform](#spring-auth-on-the-same-jelastic-platform)
    - [Frontend and backend on different sites](#frontend-and-backend-on-different-sites)
  - [What's next ?](#whats-next)
    - [Template and application code](#template-and-application-code)
  - [Microsoft Entra Azure AD oAuth2](#microsoft-entra-azure-ad-oauth2)
  - [Commands cheat-sheet](#commands-cheat-sheet)
    - [Simplified sequence diagram](#simplified-sequence-diagram)
  - [API documentation](#api-documentation)
- [Sources](#sources)

## Getting Started
These instructions will get you a copy of the project up and running on your local machine for development and testing purposes.

### Prerequisites
The Spring Boot version currently used in this project is 4.0.

The project's environment must contain these tools. Make sure that your Windows or WSL environnment variables contain the path to Java.

- [Java / openJDK 25](https://adoptium.net/fr/temurin/releases/)
- [Maven 3.9](https://maven.apache.org/docs/history.html), or the Maven wrapper of the project (`./mvnw`, recommended). Maven 3.8.7 and older can't build the project
- [MariaDB 11.4](https://mariadb.org/mariadb/all-releases/). A MySQL equivalent can also be installed with [Laragon](https://laragon.org/download/)

#### Optionnal

It is recommended to develop the app using docker.
This is not a hard requirement but it's highly encouraged.
For more info, head to the [Docker section](#docker) of this documentation.

- [Docker](https://www.docker.com/products/docker-desktop/)
- [Docker-compose](https://docs.docker.com/compose/)
- On linux or WSL (Included in Docker desktop): [Docker-buildx](https://github.com/docker/buildx)

### Environment variables and application properties

#### `.env` file
This file is used by Docker to configure the containers. The environment variables defined in `.env` can be transmitted to the container and the Spring Boot app through the `compose.yml` file.

1. DON'T modify the `env-dist` file but make a copy of it in the backend root folder.
2. Rename your copied file to `.env`.
3. If needed, change the values of the environment variables defined.

`.env` file defines :
- The environment (dev or test). Production does not run in Docker: the jar built by `./mvnw package` is deployed on a Jelastic server
- The port to use for the Spring Boot app container
- The dev or test database URL and credentials. Prod database informations should only be defined as environment variables in the production environment
- The origins (frontend URLs) allowed to call the API (`CORS_ALLOWED_ORIGINS`, comma-separated). Leave it empty to allow the local dev servers; set it to the frontend URL(s) in production

#### `application.properties` files
These files are used by Spring Boot to configure the application. They can contain hard code values or use environment variables as values.

The `application.properties` file located in the backend root folder is git ignored and let's you define configurations specific to your local environment or informations that must not be synchronized in the GIT repository. Secret keys for example.

1. DON'T modify the `application.properties-dist` file but make a copy of it in the backend root folder.
2. Rename your copied file to `application.properties`.
3. Open the file in you IDE and set the configurations you want. They will override the configurations defined in the src/main/resources folder.

## Docker

In this app, we use docker-compose, a Docker wrapper.
It allows you and other programmers to work in a same development or testing environment, starting a database container and a Spring Boot app container wich are working together.

The main commands you'll have to use are described in the [commands cheat-sheet](#commands-cheat-sheet) sub-section.

### Run dev environment using docker
First, you need to build the containers :

1. Make sure `ENVIRONMENT=dev` is set in `.env` !
2. In the `backend` folder, use the command `docker compose build`
3. Now that the containers have been built, you can start them with `docker compose up`

Note that each time you change the `ENVIRONMENT` variables, you need to use
the command `docker compose build`.

### Run test environment using docker
1. Make sure `ENVIRONMENT=test` is set in `.env` !
2. If needed, reset containers and volumes (datas) with `docker compose down -v`
3. In the `backend` folder, use the command `docker compose build`
4. Now that the containers have been built, you can start them with `docker compose up`

### Do actions from within Docker (CLI)

To manipulate your application from within a container, you simply need to
enter it using the command `docker exec -it <container name> sh`.

You're now using the container's terminal.

## Database schema (Flyway)

The database schema is created and updated by [Flyway](https://documentation.red-gate.com/flyway) migrations, applied when the application starts, in every environment except the tests. Hibernate never changes the schema: it only checks that it matches the entities (`ddl-auto=validate`) and refuses to start otherwise.

- `src/main/resources/db/migration/template` : the template's migrations, versions `V1` to `V999`
- `src/main/resources/db/migration/app` : the application's migrations, versions `V1000` and up

When you change an entity, add a new migration (e.g. `V1000__add_order_table.sql`). Never modify a migration that has already been applied to a database: Flyway checks their checksums and refuses to start. The tests don't use the migrations: they build the schema from the entities (`create-drop`).

**Dev databases created before Flyway** (by Hibernate `update`) don't start any more ("Found non-empty schema(s) ... but no schema history table"). Recreate them once, the dev data is seeded again at startup :

```bash
docker compose down -v
docker compose up
```

### Existing database

To connect the backend to a database that already contains tables (e.g. the database of a legacy application being replaced), set `FLYWAY_BASELINE_ON_MIGRATE=true`. Without it, Flyway refuses a non-empty schema without history table ("Found non-empty schema(s) ... but no schema history table").

Flyway then records a baseline at version `0` in `flyway_schema_history` and applies every migration, `V1` included. Keep in mind:

- **Name conflicts**: the migrations create `users`, `roles`, `users_app_specific_roles` and `items`. If the existing database already has one of these tables, the migration fails. In that case, prefer a separate database for the backend on the same server, and reach the legacy tables through their schema (`@Table(schema = "legacy_db")`) or a second datasource.
- **Validation**: Hibernate only validates the tables mapped by an entity, the other legacy tables are ignored. If you map an existing table, its column types must match the entity's (e.g. `TINYINT(1)` for a `boolean`), and don't write a migration creating it: it already exists.
- **Don't use it for a dev database created before Flyway** (see above): its tables have the template's names, recreate it instead.
- The variable is only read when the history table doesn't exist yet: once the baseline is recorded, it has no effect any more.

## Production deployment (Jelastic)

In production, the backend doesn't run in Docker: the jar is deployed on a Jelastic server, with Java 25.

1. Build the jar with `./mvnw package -DskipTests`. The jar is `target/<artifactId>-<version>.jar`, named after the application's `pom.xml` (`app-backend-<version>.jar` in the template, with the template's version).
2. Create an empty MariaDB database: Flyway creates the schema at the first startup. If you have to adapt to an existing non empty database, see the [Existing database](#existing-database) explanation.
3. Define these environment variables on the Jelastic node (there is no `.env` file in production) :

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (**mandatory**: without it, the `dev` profile is used, which seeds sample data) |
| `PORT` | Tomcat port (default `8080`) |
| `SPRING_DATASOURCE_URL` | e.g. `jdbc:mariadb://<host>:3306/<database>` For a DB stored in Infomaniak cloud server, the port number (3306) must not be mentionned. e.g. `jdbc:mariadb://<host>/<database>` |
| `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | Database credentials |
| `SPRING_AUTH_URL` | Base URL of spring-auth (on the same Jelastic platform, see [spring-auth on the same platform](#spring-auth-on-the-same-jelastic-platform)) |
| `SECURITY_JWT_TOKEN_SECRET_KEY` | JWT secret, the same as spring-auth's SECURITY_JWT_TOKEN_SECRET_ACCESS_KEY |
| `CORS_ALLOWED_ORIGINS` | The frontend URL(s), comma-separated (**mandatory**: empty allows the local dev servers only). If the frontend is on another site than the backend, see [Frontend and backend on different sites](#frontend-and-backend-on-different-sites) |
| `AZURE_LOGIN_URL` | spring-auth Azure login endpoint, e.g. `https://<spring-auth domain>/oauth2/login/azure`. The backend never calls it: it only redirects the user's browser to it, so it must be spring-auth's **public** URL |
| `AFTER_OAUTH2_LOGIN_URL` | This backend's `/oauth2/callback` URL. spring-auth redirects the user's browser to it with the authentication code, so it must be reachable from the browser. spring-auth only accepts it if this backend's origin (e.g. `https://template.example.jelastic.com`, scheme included) is in **spring-auth's** `CORS_ALLOWED_ORIGINS`, which it uses as the list of trusted client applications; otherwise it redirects to its own default page instead |
| `AFTER_OAUTH2_LOGIN_FRONTEND_CALLBACK` | The frontend's `/azure` URL |
| `SPRING_AUTH_CONNECT_TIMEOUT`, `SPRING_AUTH_RESPONSE_TIMEOUT` | Optional: timeouts of the calls to spring-auth (default `5s`, `10s`) |
| `FLYWAY_BASELINE_ON_MIGRATE` | Optional: `true` if the database already contains tables, see [Existing database](#existing-database) (default `false`) |
| `SESSION_COOKIE_SAME_SITE` | `SameSite` of the session cookie (`JSESSIONID`), needed only by the Azure login (`POST /oauth2/token`). Set it to `none` when the frontend is on another site than the backend, otherwise the browser doesn't send the cookie and the Azure login fails with a 401 (default `lax`) |

4. Start the jar with `java -jar <artifactId>-<version>.jar`.

### spring-auth on the same Jelastic platform

When spring-auth runs in another environment of the same Jelastic platform, its public HTTPS URL doesn't work from this backend: inside the platform, the environment's domain resolves to the private IP of the spring-auth node, so requests bypass the load balancer that handles HTTPS. Port 443 is then refused (`Connection refused`), and the application port 8080 is blocked by the Jelastic firewall (`No route to host`). The login fails with a 503 and a `spring-auth unavailable` line in the log.

Use plain HTTP on port 80 instead, which Jelastic forwards to the application port:

```properties
SPRING_AUTH_URL=http://spring-auth.example.jelastic.com
```

The traffic stays on the platform's private network; HTTPS is still used between the browser and the load balancer.

### Frontend and backend on different sites

The refresh token cookie (`refresh_token`) is created by **spring-auth**, and this backend passes it on to the browser unchanged. Its `SameSite` attribute comes from **spring-auth's** `SECURITY_REFRESH_COOKIE_SAME_SITE` variable, `Strict` by default.

When the frontend and this backend are on different sites (e.g. the frontend on `app.example.net` and the backend on `example.jelastic.com`), the browser never sends a `Strict` cookie to the backend. After a page reload, the frontend has no access token anymore, and `POST /auth/refresh` fails with a 401: the user has to log in again on every reload.

In that case, set on **spring-auth** (not on this backend), then restart it:

```properties
SECURITY_REFRESH_COOKIE_SAME_SITE=None
```

The `Set-Cookie` header of the `POST /auth/login` response must then contain `SameSite=None; Secure`. Users must log in again once, to replace their old `Strict` cookie.

The cookie is then a third-party cookie, which some browsers block (Safari, Firefox in strict mode). To avoid it, serve the backend on a subdomain of the frontend's site (e.g. `api.app.example.net`): the cookie is then a same-site one, and `Strict` works.

## What's next ?

Feel free to explore the code and create your own experiment branch to
learn about Spring Boot !

The item module is here as an example of how to create your own modules.

### Template and application code

The Java code is split in two packages under `ch.sectioninformatique.template` :

- `template` → the code shared by every application forked from this template (auth, users, roles, security, errors, the `item` example...). **Don't modify it in an application**: it is updated from the template.
- `app` → what each application adapts: its roles and permissions (`app/security`), its own domain modules, and its messages (`resources/messages/app/`).

The template never depends on `app` (checked by `TemplateArchitectureTest`). To add a domain module, copy `template/item` into a sub-package of `app`, as explained in [app.md](src/main/java/ch/sectioninformatique/template/app/app.md).

### Template and application dependencies

The Maven configuration is split the same way:

- `template/pom.xml`: the parent POM of the template, with its version and every dependency and plugin the template needs. **Don't modify it in an application**: it is updated from the template.
- `pom.xml`: the application's. It inherits everything from `template/pom.xml`; set its own `artifactId`, `name` and `description`, and add its own dependencies in its `<dependencies>`. Without a `<version>` of its own, the application has the template's version: add one below the `artifactId` to give it its own. Don't change its `<parent>` block: the template updates its version.

When an application is updated from a new version of the template (`git merge`), the two POMs merge without conflicts, since the template changes `template/pom.xml` and the version in the `<parent>` block, and the application the rest of `pom.xml`.

## Commands cheat-sheet

Here is a list of the most common commands you'll likely use !

### Docker
Build containers
`docker compose build`

Start containers
`docker compose up`

run in background
`docker compose up -d`

Enter a container with shell
`docker exec -it <container name> sh`

### Maven
Use the Maven wrapper of the project (`./mvnw`, Maven 3.9) rather than an installed `mvn`.

Run the app
`./mvnw spring-boot:run`

Downloads all the dependencies without building or compiling the app
`./mvnw dependency:resolve`

Same as `mvn dependency:resolve` but displays the dependency tree
`./mvnw dependency:tree`

Removes the previously built artefacts and .JAR file
`./mvnw clean`

Build the project into a .JAR file
`./mvnw package`

Check if the project's structure is valid
`./mvnw validate`

## Microsoft Entra Azure AD oAuth2

### Simplified sequence diagram
<p>
    <img src="src/main/resources/static/images/oauth2_sequence_diagram.png" alt="simplified oAuth 2 sequence diagram">
</p>

## API documentation

HTTP documentation for the template backend (`/auth`, `/oauth2`, `/users`, `/roles`, `/items`) is generated automatically from integration tests with **Spring REST Docs** and published as [../docs/index.html](../docs/index.html).

- **AsciiDoc template:** `src/asciidoc/index.adoc` (structure and snippet includes)
- **Snippets:** produced during tests under `target/generated-snippets/`
- **HTML:** built by Asciidoctor at `mvn package` into `target/generated-snippets-html/`
- **Contracts:** `RestDocsSnippets` (JSON field checks on happy paths)
- **Masking:** `RestDocsSensitiveDataMasking` replaces JWT and refresh-token values in snippets before HTML is built

For the full pipeline, diagrams, and maintenance rules, see [../docs/api-documentation-generation.md](../docs/api-documentation-generation.md). Process diagrams live under [../docs/process/](../docs/process/).

Quick start from `backend/` on the host (MariaDB in Docker, Maven on the host). Copy `env-dist` to `.env` first if you have not already (default dev credentials live there; do not reuse them in production):

```bash
docker compose up -d db

set -a
source .env
set +a

# On the host, use localhost instead of the Docker service name "db"
export TEST_SPRING_DATASOURCE_URL="${TEST_SPRING_DATASOURCE_URL//:\/\/db:/:\/\/localhost:}"
export SPRING_DATASOURCE_USERNAME="$DB_USERNAME"
export SPRING_DATASOURCE_PASSWORD="$DB_PASSWORD"

mvn -Dspring.profiles.active=test clean verify
mvn -Dspring.profiles.active=test clean package
cp target/generated-snippets-html/index.html ../docs/index.html
```

Run only the REST Docs-related tests:

```bash
mvn -Dspring.profiles.active=test test -Dtest=RestDocsSensitiveDataMaskingTest
mvn -Dspring.profiles.active=test test -Dtest=AuthControllerTest,OAuth2ControllerTest,UserControllerTest,RoleControllerTest,ItemControllerTest
```

After an API change: update the integration tests and `RestDocsSnippets` if payloads change, regenerate snippets and HTML, then commit `docs/index.html` if the published reference must follow.

## Sources

[Microsoft oAuth2 grant flow](https://learn.microsoft.com/en-us/entra/identity-platform/v2-oauth2-auth-code-flow)

---
