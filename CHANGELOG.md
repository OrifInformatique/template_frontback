# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.2.0] - 2026-12-17

### Fixed

- The Azure login failed with a 401 ("No Azure login to complete") in Firefox
  and Safari when the frontend is on another site than the backend: these
  browsers partition or block the backend's session cookie, even with
  `SameSite=None`. The backend no longer uses an HTTP session: after the Azure
  login, `GET /oauth2/callback` redirects to the frontend with spring-auth's
  one-time code (`/azure?code=&userId=`), and the frontend sends it in the body
  of `POST /oauth2/token`, which exchanges it with spring-auth. A code that is
  unknown, expired or already used answers `404`.

### Removed

- Backend: the `SESSION_COOKIE_SAME_SITE` variable, and the HTTP session
  (session policy `STATELESS`, formerly `ALWAYS`).

### Upgrading an application from 1.1.x

1. Remove `SESSION_COOKIE_SAME_SITE` from the production environment.
2. Deploy the backend and the frontend together: an older frontend can no
   longer complete an Azure login with the new backend, and conversely.

## [1.1.1] - 2026-12-16

### Fixed

- Backend: the jar of the template was named `app-backend-0.1.0-SNAPSHOT.jar`
  whatever the template's version. `backend/pom.xml` no longer sets a version
  of its own, so the application has the template's version
  (`app-backend-1.1.1.jar`). An application that wants its own version adds a
  `<version>` below its `artifactId`.

## [1.1.0] - 2026-12-16

The template's dependencies are now separated from the application's, so that
an application can be updated from a new version of the template without
conflicts in its dependency files. See "Upgrading an application from 1.0.0"
below.

### Changed

- Backend: the template's dependencies, plugins and build configuration are in
  a parent POM, `backend/template/pom.xml` (`spring-template-parent`), never
  modified in an application. `backend/pom.xml` is the application's: it
  inherits from the parent and only declares its own `artifactId`, `version`
  and dependencies. The jar is named after the application
  (`app-backend-<version>.jar` in the template, formerly
  `spring-template-<version>.jar`).
- Frontend: the template's dependencies, build tools included, are in
  `frontend/src/template/package.json` (npm workspace
  `@orif-informatique/template-frontend`), never modified in an application.
  The root `package.json` is the application's: its own name, version and
  dependencies, added with a plain `npm install <package>`.
- The template's version is now set in `backend/template/pom.xml` (and the
  `<parent>` block of `backend/pom.xml`) and in
  `frontend/src/template/package.json`.
- Frontend: Babel is configured in `babel.config.json` (formerly `.babelrc`).
- Frontend: Storybook 11 (formerly 10).
- Backend: after an Azure login, `POST /oauth2/token` relays the refresh token
  cookie as spring-auth sent it, like a standard login, with spring-auth's
  lifetime.

### Removed

- Backend: the `SECURITY_JWT_TOKEN_ACCESS_TOKEN_LIFETIME` and
  `SECURITY_JWT_TOKEN_REFRESH_TOKEN_LIFETIME` variables: the token lifetimes
  are set by spring-auth only.

### Fixed

- Frontend: a production build showed a blank page (the bundle called React's
  development JSX runtime).
- Frontend: the Apache `.htaccess` of the published app returns a real 404 for
  a missing static file instead of `index.html`, never caches `index.html`,
  caches the hashed webpack files as immutable, and no longer causes a 500
  without `mod_rewrite`.
- Backend: the Azure login failed with a 401 when the frontend is on another
  site than the backend. `SESSION_COOKIE_SAME_SITE` (default `lax`) can be set
  to `none`, and the session cookie is always `Secure` in production.
- Backend: no more JVM warning about native access at the first call to
  spring-auth (`Enable-Native-Access` in the jar manifest).

### Security

- Frontend: Storybook 11 fixes a path traversal in webpack-dev-middleware
  (GHSA-g84c-rxfj-3j2c), and minimatch is forced to 11 in
  fork-ts-checker-webpack-plugin (GHSA-g3hv-75wg-m249, GHSA-c859-jr93-m5j4).
  Both only affected the development tools. The remaining css-what advisories
  (moderate) only concern the formatting of build error messages by
  html-webpack-plugin, and have no fix yet.

### Upgrading an application from 1.0.0

1. Merge the template into the application (`git merge`).
2. Backend: `backend/pom.xml` probably conflicts. Keep the template's version
   of the file, then set the application's own `artifactId`, `version`, `name`
   and `description`, and add back the dependencies the application had added
   in its `<dependencies>`. Take `backend/template/pom.xml` as is. The jar name
   changes: update the deployment if it refers to `spring-template-*.jar`.
3. Frontend: same for `frontend/package.json`: keep the template's version of
   the file, set the application's own `name` and `version`, and add back the
   application's own dependencies (`npm install <package>`). Take
   `frontend/src/template/package.json` as is. Then run `npm install`, which
   also resolves the conflicts of `package-lock.json`.
4. Remove `SECURITY_JWT_TOKEN_ACCESS_TOKEN_LIFETIME` and
   `SECURITY_JWT_TOKEN_REFRESH_TOKEN_LIFETIME` from `.env` and from the
   production environment.
5. In production, if the frontend is on another site than the backend, set
   `SESSION_COOKIE_SAME_SITE=none`.

From 1.1.0 on, the dependency files of the template and of the application
merge without conflicts: see `frontend/README.md` and `backend/README.md`.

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

[1.2.0]: https://github.com/OrifInformatique/template_frontback/releases/tag/v1.2.0
[1.1.1]: https://github.com/OrifInformatique/template_frontback/releases/tag/v1.1.1
[1.1.0]: https://github.com/OrifInformatique/template_frontback/releases/tag/v1.1.0
[1.0.0]: https://github.com/OrifInformatique/template_frontback/releases/tag/v1.0.0
