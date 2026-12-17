# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repository overview

This is a full-stack starter template with a React frontend and a Spring Boot backend, meant to be forked as the base for new applications. It ships with a `user` module (soft-delete, roles/permissions) and an `item` module (a worked CRUD example to copy when adding new domain modules). Authentication itself is **not** implemented here: it is delegated to an external `spring-auth` service (https://github.com/OrifInformatique/spring-auth) that this backend talks to over HTTP/WebClient.

Two independent projects live side by side:
- `backend/` — Spring Boot 4.0 / Java 25 REST API
- `frontend/` — React 19 SPA built with Webpack 5 and Tailwind

## Common commands

### Backend (`backend/`)

Use the Maven wrapper (`./mvnw`, Maven 3.9): the asciidoctor plugin needs Maven 3.8.8+, an older installed `mvn` fails at `package`.

```bash
./mvnw spring-boot:run              # run the app
./mvnw test                         # run all tests
./mvnw test -Dtest=ItemServiceTest  # run a single test class
./mvnw test -Dtest=ItemServiceTest#methodName   # run a single test method
./mvnw clean                        # remove target/ build artifacts
./mvnw package                      # build the .jar (also generates REST Docs via asciidoctor)
./mvnw validate                     # sanity-check project structure
```

Docker (preferred dev workflow):
```bash
docker compose build     # rebuild after changing ENVIRONMENT in .env
docker compose up        # start app + MariaDB containers
docker compose up -d     # same, detached
docker exec -it <container name> sh   # shell into a running container
```

Setup: copy `env-dist` → `.env` and `application.properties-dist` → `application.properties` (both are gitignored; never edit the `-dist` originals). `.env` controls `ENVIRONMENT` (dev/test; production is not Docker, the jar is deployed on Jelastic), the Tomcat port, DB URLs/credentials, the `spring-auth` base URL, Azure OAuth2 URLs, JWT secret/lifetimes, and the CORS allowed origins (`CORS_ALLOWED_ORIGINS`, comma-separated; empty = the local dev servers).

### Frontend (`frontend/`)

```bash
npm install
npm run serve             # webpack-dev-server on PORT from .env (default 4000), proxies /auth, /oauth2, /users, /items, /roles to BACKEND_API_URL
npm run build              # production build
npm run storybook          # Storybook on :6006
npm run build-storybook
```

Setup: copy `.env-template` → `.env` and adjust `APP_ROOT` if not serving from `/`.

There is no configured test runner or linter in `frontend/package.json` — don't assume `npm test` or `npm run lint` exist.

## Architecture

### Backend: `template` vs `app`, layered, module-per-domain

Code under `ch.sectioninformatique.template` is split in two packages with different ownership, like the frontend:

- `template/` — shared by every application forked from this template, **never modified in client apps**: `auth`, `common` (errors/exceptions), `config`, `item` (the CRUD example), `security`, `user`.
- `app/` — what each application adapts: `app/security` (its roles and local permissions, see below), its own domain modules, and its messages.

The template **never imports** `app` (enforced by `TemplateArchitectureTest`, ArchUnit): when the template needs something from the application, it declares an interface in `template` that `app` implements (e.g. `RoleDefinitions`). Entry point: `Application.java`, in the root package so component scanning covers both (run this class, not a differently-named `*Application`). Paths below without a prefix are relative to `template/`. Maven follows the same split: `backend/template/pom.xml` (`spring-template-parent`, packaging `pom`) holds the template's version and every dependency/plugin the template needs (never modified in client apps); `backend/pom.xml` is the application's (its artifactId, optional own `<version>` — the template's is inherited without one — and own dependencies), inheriting from it through `<parent>` with `relativePath` `template/pom.xml`. A new template version is bumped in `template/pom.xml` and in that `<parent>` block.

Each domain module generally follows Controller → Service → Repository, e.g. for `item`:

- `ItemController` — `@RestController`, endpoints guarded with `@PreAuthorize("hasAuthority('item:read')")` etc.
- `ItemService` — business logic, ownership checks on the item through `security/AuthenticatedUser.canActOn()` (`item:update-self`/`-all`, `item:delete-self`/`-all`; restore uses the delete pair), talks to repositories
- `ItemRepository` (+ `ItemRepositoryImpl` for custom queries) — Spring Data JPA
- `ItemExceptions` — nested custom exceptions for this domain, thrown from the service and caught by the global handler
- `ItemBuilder`, `ItemSeeder`, `ItemDto`, `ItemRequestDto` — builder, dev data seeding, response DTO, request DTO (only the client-settable fields)

**Database schema: Flyway, never Hibernate.** Migrations in `resources/db/migration/template` (template, `V1`–`V999`) and `resources/db/migration/app` (application, `V1000`+, `out-of-order` enabled so new template migrations still apply); `ddl-auto=validate` in dev and prod, so any entity change needs a new migration. Tests disable Flyway and use `create-drop`. Never edit an applied migration. Production deploys the jar on Jelastic (not Docker): see `backend/README.md` for the required environment variables.

**`item` is the canonical example module** — when adding a new domain, copy it into a sub-package of `app` (e.g. `app/order`) rather than inventing a new pattern, add its permissions to `app/security/AppPermissionEnum` and grant them in `AppRoleDefinitions` (see `app/app.md`). `user` follows the same shape but is more complex (soft delete + dual role model, see below).

### Auth is delegated, not implemented locally

`auth/AuthController` (`/auth/login`, `/auth/refresh`, `/auth/logout`) and `auth/OAuth2Controller` (`/oauth2/*`, Azure login) do not perform authentication themselves — they relay requests to the external `spring-auth` service, with the same paths as spring-auth (user creation and password change are `POST /users` and `PUT /users/me/password`), via `auth/AuthClient` (a Spring WebFlux `WebClient` it builds itself, with connect/response timeouts — `SPRING_AUTH_CONNECT_TIMEOUT`/`SPRING_AUTH_RESPONSE_TIMEOUT`, default 5s/10s; an unreachable or silent spring-auth becomes a 503 `SpringAuthUnavailableException`). `spring-auth`'s base URL comes from `SPRING_AUTH_URL` in `.env`. Locally-issued JWTs from `spring-auth` are then validated on every request by `security/JwtAuthFilter` + `security/UserAuthenticationProvider`, which populate the Spring Security context. See `docs/frontend_backend_auth_architecture.mmd`/`.png` and `docs/process-documentation.md` for full sequence diagrams (standard login, Azure OAuth2 login, refresh token flow).

Azure OAuth2 login is a three-party redirect dance (Frontend ↔ this Backend ↔ spring-auth ↔ Azure): the backend receives spring-auth's one-time auth code at `GET /oauth2/callback` (`AFTER_OAUTH2_LOGIN_URL`) and redirects the browser to the frontend's `/azure` (`AFTER_OAUTH2_LOGIN_FRONTEND_CALLBACK`) with `?code=&userId=`; the frontend posts them to `POST /oauth2/token`, which exchanges the code with spring-auth for the tokens. No HTTP session is used (`SessionCreationPolicy.STATELESS`): a session cookie would be a third-party cookie when the frontend is on another site, which Firefox and Safari block or partition.

### Roles and permissions

Roles come in **two clearly separated kinds**. Each role grants `ROLE_*` plus a set of **local** permissions (`security/Permission` interface, e.g. `item:read`), resolved by `security/RoleService.authoritiesOf(...)`. Controllers authorize with `@PreAuthorize("hasAuthority('item:write')")`-style expressions, sometimes combined with `hasRole(...)`.

The template reads the application's roles only through `security/RoleDefinitions`, implemented by `app/security/AppRoleDefinitions`. Permission enums: `security/PermissionEnum` (the template's, `item:*`) and `app/security/AppPermissionEnum` (the application's). The **global** permissions (`user:*`) are deliberately in neither: they are owned by spring-auth and must never be granted locally.

- `security/MainRoleEnum` (USER, MANAGER, ADMIN) — the **main roles**, defined and managed by the external `spring-auth` service. They are **not** persisted here: they arrive in the JWT `mainRole` claim. Their **global** permissions (`user:*`, plus `ROLE_*`) come from spring-auth in the JWT `permissions` claim; the **local** permissions (e.g. `item:*`) each main role gets in this app are defined in `AppRoleDefinitions`. `UserAuthenticationProvider.validateToken` merges both. In tests, `SpringAuthPermissions.grant(dto)` simulates the spring-auth claim before `createToken`. On `User`, `mainRole` is a plain `@Enumerated` column (no FK), synced from the token by `UserService.updateMainRole` and changed globally through `PUT /users/{id}` (`AuthClient.changeMainRole`).
- `app/security/LocalRoleEnum` (LOCAL_MANAGER, + whatever a fork adds; implements `security/LocalRole`) — the **local roles**, defined only in this app. These are the ones persisted in the `roles` table via the `Role` entity (`name` is a plain string, seeded by `RoleSeeder` from `RoleDefinitions.localRoles()`) and assigned to users as `Set<Role> appSpecificRoles`, set purely against the local DB through `PUT /users/{id}` (`appSpecificRoles`).

Don't conflate the two: a new local role goes in `app/security/LocalRoleEnum` (and is auto-seeded); the main-role vocabulary is owned by `spring-auth`, so `MainRoleEnum` only mirrors it. A role still in the `roles` table but no longer declared grants nothing.

The template's tests don't use the application's roles: `TestRoleDefinitions` (a `@Primary` bean in the test sources, with `TestLocalRoleEnum`) replaces `AppRoleDefinitions`, so template tests pass whatever roles a fork defines.

`GET /roles` returns both kinds through a uniform `RoleDto` (`id` null for main roles, `type` = `MAIN`/`LOCAL`, plus `permissions`), filtered by `?scope=` (`local` default / `main` / `all`) — same enum-param pattern as `?status=` (users) and `?scope=` (user deletion), bound by converters in `config/WebMvcConfig`.

`User` also supports soft delete (`deleted` flag, default repository queries exclude it) alongside a separate permanent/hard-delete path (`UserRepositoryPermanentDelete`, `DELETE /users/{id}?permanent=true`) that also cleans up the `users_app_specific_roles` join table first.

### Error handling and i18n

Domain exceptions extend `common/exceptions/AppException` (carries an HTTP status) and implement `MessageKeyProvider` (exposes an i18n message key + format args) rather than a hardcoded message. `common/exceptions/GlobalExceptionHandler` is the single `@ControllerAdvice` that catches these, resolves the key through Spring's `MessageSource` against the request locale, and returns a standardized `common/errors/ErrorResponse` JSON body (`timestamp`, `status`, `error`, `message`, plus `fieldErrors` on validation errors — the same format as spring-auth). Errors raised before Spring MVC (JWT filter, `UserAuthenticationEntryPoint` for 401, `CustomAccessDeniedHandler` for 403) write the same body through `common/errors/ErrorResponseWriter`. Never return an error with an empty body or a raw exception message.

Message bundles are split per domain: `resources/messages/template/{common,auth,item,security,user}/messages_{en,fr}.properties` for the template, and `resources/messages/app/` (optionally with per-domain sub-folders) for the application. Every bundle under `messages/` is auto-discovered by `config/LocaleConfig`, which looks up the `app` bundles first: an application overrides a template message by redefining its key in `messages/app/`, never by editing `messages/template/`. When adding a new exception, add message keys to the matching domain bundle in both languages rather than inlining a string. Locale comes from the `lang` query param (applied by an interceptor in `config/LocaleConfig`, and read directly by `ErrorResponseWriter`), otherwise from `Accept-Language` (English when absent). Bundles escape apostrophes as `''` (the message source always applies `MessageFormat`).

### Frontend: `template/` vs `features/`

`frontend/src/` is split in two folders with different ownership:

- `template/` — modules shared by every application forked from this template, **never modified in client apps**: `auth/` (zustand `authStore`, `apiClient.js` axios instance with JWT refresh interceptors, `requireRole`, `useLayoutAuth`, login / Azure callback / change-password screens and their `ui/api/` calls), `users/` (user administration) and `items/` (CRUD example). Every user-visible string in `template/` must go through i18n so client apps never have to edit it.
- `features/` — everything each application customizes: `layouts/MainLayout` (header, logo, footer), `home/`, `admin/` (admin shell with its NavBar, nests `template/users`), and the `common` i18n namespace (`features/locales/`).

Imports only go `features → template`, never the other way.

Dependencies follow the same split: `src/template/package.json` (npm workspace `@orif-informatique/template-frontend`) holds the template's version and all its dependencies, build tools included (never modified in client apps); the root `package.json` is the application's (its name, version and own dependencies, added with a plain `npm install <pkg>`), but also carries the settings npm only reads at the root (`type`, `workspaces`, `scripts`, `overrides`), which stay the template's. A new template version is bumped in `src/template/package.json`, not in the root one. One generated `package-lock.json` at the root; after merging a new template version, lockfile conflicts are resolved by running `npm install`, never by hand. Babel is configured project-wide in `babel.config.json` (a `.babelrc` would not apply inside the workspace).

Routing is centralized in `src/index.js` (React Router v7); all routes are nested under `MainLayout`. `i18n.js` auto-discovers **every** `locales/<lang>/<namespace>.json` file under `src/` via `import.meta.webpackContext` — dropping a new `locales/en/foo.json` + `locales/fr/foo.json` pair is enough to register a new i18n namespace, no manual wiring needed.

State: `zustand` is used for feature-local stores (e.g. `template/auth/authStore.jsx` holds the authenticated user/tokens). No global app-wide store — keep new stores scoped to their module.

The dev server proxies `/auth`, `/oauth2`, `/users`, `/items`, `/roles` requests to `BACKEND_API_URL` (`pathFilter` in `webpack.config.js`) — when adding a new backend module with its own top-level path, add it there too.

## Notes

- Both `README.md`s (root, `backend/`, `frontend/`) contain more detailed one-time setup instructions (prerequisites, Docker walkthroughs, Azure OAuth2 sequence diagrams) — consult them for environment setup questions.
- `docs/process-documentation.md` has an in-depth, kept-up-to-date module-by-module reference with class/sequence diagrams for the backend; check it before making non-trivial backend architecture changes.
- Backend REST API docs are auto-generated from tests via Spring REST Docs + Asciidoctor (`mvn package`), output to `backend/target/generated-snippets-html` / `docs/index.html`.
