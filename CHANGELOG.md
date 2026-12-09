# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.0] - 2026-12-04

First release of the full-stack template: a Spring Boot backend and a React
frontend, to fork as the base of new applications. Authentication is delegated
to [spring-auth](https://github.com/OrifInformatique/spring-auth).

### Requirements

- Backend: Java 25, Maven 3.9 or newer (use the Maven wrapper, `./mvnw`),
  MariaDB (tested with 11.4)
- Frontend: Node.js and npm (tested with Node.js 24)
- spring-auth (tested with 1.2.0), sharing its JWT secret with the backend

### Added

#### Backend (Spring Boot 4.0)

- Authentication relayed to spring-auth: login, refresh token (cookie),
  logout, password change, and Azure (Microsoft Entra) OAuth2 login. The JWTs
  issued by spring-auth are validated on every request.
- Calls to spring-auth with connect and response timeouts
  (`SPRING_AUTH_CONNECT_TIMEOUT`, `SPRING_AUTH_RESPONSE_TIMEOUT`): an
  unreachable or silent spring-auth is answered 503.
- Users: list (active, deleted or all), creation, update, soft and permanent
  deletion (local or global), restoration. Local users are synchronized with
  spring-auth and share its user ids.
- Roles and permissions: main roles owned by spring-auth (USER, MANAGER, ADMIN),
  local roles defined by the application, endpoints protected by permissions
  (`GET /roles` lists both kinds).
- `item` module: a complete CRUD example (with soft delete and restoration) to
  copy when adding a domain module. Updating, deleting and restoring an item
  need a `-self` permission (own items only) or an `-all` permission (every
  item): `item:update-self` / `item:update-all`, `item:delete-self` /
  `item:delete-all` (restoring uses the delete permissions). The
  `AuthenticatedUser` bean checks such a pair, for reuse in other modules.
- Code split between `template` (shared by every forked application, never
  modified there) and `app` (what each application adapts), checked by an
  ArchUnit test.
- Database schema managed by Flyway: template migrations `V1`–`V999`,
  application migrations `V1000` and up. Hibernate only validates the schema.
  `FLYWAY_BASELINE_ON_MIGRATE=true` lets the backend start on a database that
  already contains tables (e.g. shared with a legacy application).
- Standardized JSON error responses, with messages in English and French
  (`lang` parameter or `Accept-Language`).
- CORS origins configured with `CORS_ALLOWED_ORIGINS`.
- REST API documentation generated from the tests (Spring REST Docs).
- Docker Compose environments for dev and test.
- Production deployment as a jar (documented for Jelastic in `backend/README.md`).

#### Frontend (React 19, Webpack 5, Tailwind)

- Login with a local account or with Azure, automatic access token refresh,
  password change.
- Administration of users (creation, update, roles, deletion, restoration) and
  items, shown according to the user's permissions.
- Code split between `template` (shared modules) and `features` (what each
  application adapts: layout, home page, administration shell).
- Translations in English and French, with automatic discovery of the
  translation files.
- Storybook for the UI components.
- Production build with the backend URL taken from `.env` or the build
  environment (`BACKEND_API_URL`, mandatory).

### Security

- Passwords and request bodies are never written to the browser console.
- Only `APP_ROOT` and `BACKEND_API_URL` are compiled into the frontend bundle.
- No known vulnerability in the frontend's production dependencies
  (react-router 7.18.7).

[1.0.0]: https://github.com/OrifInformatique/template_frontback/releases/tag/v1.0.0
