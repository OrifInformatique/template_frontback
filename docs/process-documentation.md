# Application Documentation

## Table of Contents

- [Application Documentation](#application-documentation)
  - [Table of Contents](#table-of-contents)
  - [Overview](#overview)
  - [1. Backend](#1-backend)
    - [1.1 General Information](#11-general-information)
    - [1.2 Root Files](#12-root-files)
    - [1.3 Root Folders](#13-root-folders)
    - [1.4 Source Structure (`src`)](#14-source-structure-src)
      - [1.4.1 `main`](#141-main)
      - [1.4.2 `test`](#142-test)
    - [1.5 Main Java Modules (`main/java`)](#15-main-java-modules-mainjava)
    - [1.6 Auth Module (`main/java/template/auth`)](#16-auth-module-mainjavatemplateauth)
    - [1.7 User Module (`main/java/template/user`)](#17-user-module-mainjavatemplateuser)
    - [1.8 Security Module (`main/java/template/security`)](#18-security-module-mainjavatemplatesecurity)
    - [1.9 Error and Exception Management (`main/java/template/common`)](#19-error-and-exception-management-mainjavatemplatecommon)
    - [1.10 Item Module (`main/java/template/item`)](#110-item-module-mainjavatemplateitem)
    - [1.11 Localization and Messages (`main/java/template/config` + `resources/messages`)](#111-localization-and-messages-mainjavatemplateconfig--resourcesmessages)
    - [1.12 Application Package (`main/java/app`)](#112-application-package-mainjavaapp)
  - [2. Today's Branch Updates (2026-03-10)](#2-todays-branch-updates-2026-03-10)
  - [Related Documentation](#related-documentation)

---

## Overview

This document describes the **structure, components, and processes** of the backend application, including configuration files, folder organization, and module responsibilities.

This backend powers a **multi-user test system**, providing:

- Secure authentication and authorization (delegated to spring-auth)
- User and role management
- Stock and inventory tracking

![Frontend and Backend Architecture](frontend_backend_auth_architecture.png)  
_Illustrates interactions between the frontend and backend modules, as well as the `spring-auth` app._

---

## 1. Backend

### 1.1 General Information

**Tools & Dependencies:**

- Java / OpenJDK 25
- Spring Boot 4.0
- Maven 3.9
- MariaDB 11.4
- Docker Desktop

> **Note:** Detailed setup and run instructions are provided in the project’s main [`README.md`](../README.md).

---

### 1.2 Root Files
| File                     | Description                                                      |
| ------------------------ | ---------------------------------------------------------------- |
| `pom.xml`                | The application's POM: its artifactId and own dependencies, and its version (the template's when it has none). Inherits from `template/pom.xml`. |
| `template/pom.xml`       | Parent POM of the template: its version, dependencies, plugins and build configuration. Never modified in an application. |
| `init.sql`               | SQL script to create and initialize the database schema.         |
| `Dockerfile`             | Defines Docker image build stages and application setup.         |
| `compose.yml`            | Configures Docker environment and additional services.           |
| `application.properties` | Global configuration properties for Spring Boot.                 |
| `.env`                   | Environment variables for local development and deployment.      |

---

### 1.3 Root Folders

| Folder   | Description                                                       |
| -------- | ----------------------------------------------------------------- |
| `src`    | Contains the application’s source code and resources.             |
| `target` | Compiled classes and build artifacts.                             |
| `docs`   | Project documentation: API reference (`index.html`, generated) and manual docs (architecture, diagrams). |

---

### 1.4 Source Structure (`src`)

#### 1.4.1 `main`

Contains the core functionality of the application.

- **`java`** – Source code (controllers, services, entities, configurations, etc.)
- **`resources`** – Configuration files, static resources, and templates

#### 1.4.2 `test`

Contains test classes for unit and integration tests.

- **`java`** – Test classes corresponding to the application’s source code
- **`resources`** – Test-specific configuration or data

> _Tests live under `src/test/java/ch/sectioninformatique/template` (unit/integration).
> REST Docs snippets are generated during test execution._

---

### 1.5 Main Java Modules (`main/java`)

The code is split in two packages under `ch.sectioninformatique.template`:

- **`template`** – code shared by every application forked from this template. It is **never modified** in an application, only updated from the template.
- **`app`** – what each application adapts (its roles and permissions, its own domain modules, see [1.12](#112-application-package-mainjavaapp)).

The template never depends on `app` (checked by the test `TemplateArchitectureTest`): when it needs something from the application, it declares an interface that `app` implements (e.g. `RoleDefinitions`).

| Module                    | Responsibility                                                                                                                                                                   |
| ------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template/common`         | Global error and exception handling used throughout the application.                                                                                                             |
| `template/auth`           | Handles authorization processes such as login and registration; controllers delegate to the [`spring-auth`](https://github.com/OrifInformatique/spring-auth) service via `AuthClient`. |
| `template/config`         | Cross-cutting configuration including locale resolution, message source registration, and validation message integration.                                                      |
| `template/item`           | Worked CRUD example (with security guards), to copy into `app` when adding a domain module.                                                                                    |
| `template/security`       | Security-related classes: JWT filters, CORS, roles and permissions, authentication management.                                                                                  |
| `template/user`           | Manages user profiles, roles, and permissions.                                                                                                                                  |
| `app/security`            | The application's roles and local permissions (`AppRoleDefinitions`, `LocalRoleEnum`, `AppPermissionEnum`).                                                                    |
| `Application.java`    | Main Spring Boot entry point containing the `main()` method, in the root package so that component scanning covers `template` and `app`. Run the project from this class.      |

---

### 1.6 Auth Module (`main/java/template/auth`)

```mermaid
sequenceDiagram
    participant Client
    participant AuthController
    participant AuthClient
    participant spring-auth

    Client->>AuthController: /auth/login with credentials
    AuthController->>AuthClient: authClient.login(credentialsDto)
    AuthClient->>spring-auth: POST /auth/login with credentials
    spring-auth-->>AuthClient: Response with UserDto and token
    AuthClient-->>AuthController: UserDto wrapped in ResponseEntity
    AuthController-->>Client: Response with UserDto and access token
```
_Sequence Diagram showing the actual authentication flow with spring-auth delegation._



```mermaid
sequenceDiagram
    participant Frontend
    participant Backend
    participant spring-auth
    participant Azure
 
    Note over Frontend,Backend: Redirect frontend to spring-auth Azure endpoint
    Frontend->>Backend: GET /oauth2/login/azure
    Backend->>Backend: Create URI for spring-auth Azure endpoint with [/oauth2/callback url]
    Backend-->>Frontend: Redirect to spring-auth Azure endpoint with [/oauth2/callback url]

    Note over Frontend,Azure: Azure login process
    Frontend->>spring-auth: /oauth2/login/azure with [backend /oauth2/callback url]
    spring-auth->>spring-auth: /oauth2/authorization/azure Spring security's authorisation endpoint
    spring-auth->>Azure: Initiate Azure login process
    Azure-->>Frontend: (If needed, redirect frontend to Azure login form)
    Frontend->>Azure: (If needed, display Azure login form)
    Azure-->>spring-auth: /oauth2/success with OAuth2AuthenticationToken

    Note over Frontend, spring-auth: Create jwt tokens and send them to the frontend
    spring-auth->>spring-auth: Create or get the Azure user in spring-auth database
    spring-auth->>spring-auth: Generate a temporary AuthCode to exchange with client's backend
    spring-auth->>Backend: GET /oauth2/callback with temporary AuthCode
    Backend->>spring-auth: /oauth2/token with the temporary AuthCode
    spring-auth-->>Backend: Response with userDto, access and refresh tokens
    Backend->>Backend: Create or get the user in local database
    Backend->>Backend: Store the userDto and tokens in session
    Backend->>Frontend: Redirect to the [frontend callback url]
    Frontend->>Backend: POST /oauth2/token get the userDto and tokens from session
    Backend-->>Frontend: Response with userDto and tokens and delete them from the session (single use)
```
_Sequence Diagram showing login with Azure_

```mermaid
sequenceDiagram
    participant Client
    participant AuthController
    participant AuthClient
    participant spring-auth
    participant UserService
    Client->>AuthController: POST /auth/login with credentials
    AuthController->>AuthClient: login(credentialsDto)
    AuthClient->>spring-auth: POST /auth/login
    spring-auth-->>AuthClient: UserDto + refresh_token cookie
    AuthClient-->>AuthController: ResponseEntity<UserDto>
    AuthController->>Client: UserDto + refresh_token cookie

    Note over AuthController,spring-auth: User creation (UserController, POST /users)
    Client->>AuthController: POST /users with RegisterDto
    AuthController->>AuthClient: register(registerDto)
    AuthClient->>spring-auth: POST /users
    spring-auth-->>AuthClient: Success response
    AuthClient-->>AuthController: ResponseEntity
    AuthController->>UserService: register(registerDto)
    UserService->>UserService: Save user locally
    AuthController->>Client: Success response
```
_Sequence Diagram showing the authentication and registration flows through AuthClient to spring-auth._

```mermaid
sequenceDiagram
    participant Client
    participant template_frontback
    participant spring-auth
    participant database

    Client->>template_frontback: /auth/login with credentials
    template_frontback->>spring-auth: /auth/login with credentials
    spring-auth->>database: store new refresh 
    spring-auth-->>template_frontback: response with refresh token cookie
    template_frontback->>Client: response with refresh token cookie
    Client->>template_frontback: /auth/refresh with refresh token in body
    template_frontback->>spring-auth: /auth/refresh with refresh token in body
    spring-auth->>database: Check if token exist
    database->>spring-auth: Confirm that token exist
    spring-auth->>database: store new refresh token
    spring-auth->>template_frontback: send new access token in body with new refresh token in cookie
    template_frontback->>Client: send new access token in body with new refresh token in cookie
    Client->>template_frontback: /users/... with access token
```
_Sequence Diagram showing an example of the refresh token workflow._

| File                     | Description                                                                                                     |
| ------------------------ | --------------------------------------------------------------------------------------------------------------- |
| `AuthController.java`    | Authentication endpoints that relay requests to `spring-auth` via `AuthClient`.                                 |
| `AuthClient.java`        | WebClient proxy for communicating with the external `spring-auth` application.                                  |
| `CredentialsDto.java`    | Data Transfer Object (DTO) for login credentials.                                                               |
| `RegisterDto.java`       | DTO for user registration.                                                                                      |
| `RefreshRequestDto.java` | DTO for refresh token requests.                                                                                 |
| `PasswordUpdateDto.java` | DTO for password update operations.                                                                             |
| `TokenResponseDto.java`  | DTO for authentication token responses.                                                                         |
| `MessageResponseDto.java`| DTO for general message-based responses.                                                                        |

> **Reference:** `AuthController` acts as a relay layer to the [`spring-auth`](https://github.com/OrifInformatique/spring-auth) repository via `AuthClient`. For the core authentication implementation, see the `spring-auth` repository.

---

### 1.7 User Module (`main/java/template/user`)

```mermaid
classDiagram
    class User {
        +long id
        +String firstName
        +String lastName
        +String login
        +Date createdAt
        +Date updatedAt
        +boolean deleted
        +MainRoleEnum mainRole
        +Set<Role> appSpecificRoles
        +String getUsername()
        +boolean isEnabled()
    }

    class Role {
        +long id
        +String name
        +String description
        +Date createdAt
        +Date updatedAt
    }

    class UserDto {
        <<DTO>>
        +Long id
        +String firstName
        +String lastName
        +String login
        +String token
        +boolean deleted
        +String mainRole
        +List~String~ appSpecificRoles
        +List~String~ permissions
    }

    class RegisterDto {
        <<DTO>>
        +String firstName
        +String lastName
        +char[] password
    }

    class UserMapper {
        <<abstract>>
        #RoleService roleService
        +UserDto toUserDto(User user)
        +User signUpToUser(RegisterDto registerDto, Long userId)
        +List~String~ authoritiesToPermissions(Collection~GrantedAuthority~ authorities)
    }

    %% Relationships
    User --> "0..*" Role : appSpecificRoles
    UserMapper ..> User : uses
    UserMapper ..> UserDto : creates
    UserMapper ..> RegisterDto : uses
```

_Class Diagram showing the `User`, `Role`, `UserDto`, and `RegisterDto` structure._

```mermaid
sequenceDiagram
    participant Client
    participant JwtAuthFilter
    participant SecurityLayer
    participant UserController
    participant UserService
    participant UserRepository
    participant UserRepositoryImpl
    participant UserMapper

    Note over Client,UserController: Get Current User
    Client->>JwtAuthFilter: GET /users/me with JWT token
    JwtAuthFilter->>UserController: Authorized UserDto from SecurityContext
    UserController->>UserService: addLocalRolesAndPermissions(currentUser, id)
    UserController->>Client: UserDto with local roles and all permissions

    Note over Client,UserController: Get Users (status = ACTIVE | DELETED | ALL)
    Client->>JwtAuthFilter: GET /users?status=ACTIVE with JWT token
    JwtAuthFilter->>UserController: Authorized (requires user:read)
    UserController->>UserService: allUsers() / deletedUsers() / allWithDeletedUsers()
    UserService->>UserRepository: findAllByDeletedFalse() / findAllDeleted() / findAllIncludingDeleted()
    UserRepository-->>UserService: List<User>
    UserService-->>UserController: List<User>
    UserController->>Client: List of Users

    Note over Client,AuthClient: Update User (profile, main role, app-specific roles)
    Client->>SecurityLayer: PUT /users/{userId}
    SecurityLayer->>UserController: Authorized (requires user:update)
    UserController->>UserService: updateUser(userId, UserUpdateDto, token)
    UserService->>AuthClient: updateUser(token, userId, profile)
    AuthClient-->>UserService: Global user from spring-auth
    note right of UserService: Main role changed in spring-auth only if given and different
    UserService->>AuthClient: changeMainRole(token, userId, role)
    UserService->>UserRepository: save(user) with global data and app-specific roles
    UserController->>Client: 200 with the updated UserDto

    Note over Client,UserRepositoryImpl: Permanent Local Deletion (hard delete)
    Client->>UserController: DELETE /users/{userId}?permanent=true
    UserController->>UserService: deleteUserPermanent(userId)
    UserService->>UserRepositoryImpl: deletePermanentlyById(userId)
    UserRepositoryImpl->>UserRepositoryImpl: delete users_app_specific_roles links first
    UserRepositoryImpl->>UserRepositoryImpl: delete users row
    UserService-->>UserController: Success
    UserController-->>Client: Localized success message
```

_Sequence Diagram showing an example of the user management flow._

| File                           | Description                                                                        |
| ------------------------------ | ---------------------------------------------------------------------------------- |
| `User.java`                    | Entity class representing a user in the system. Supports soft-deletion and dual role management (main + app-specific). |
| `UserClient.java`              | WebClient proxy for communicating user operations with the external `spring-auth` application. |
| `UserController.java`          | Contains REST endpoints for user management (CRUD, profile, etc.).                 |
| `UserDto.java`                 | DTO for communication between backend and frontend.                                |
| `UserMapper.java`              | Handles conversion between `User` entities and `UserDto` objects.                  |
| `UserRepository.java`          | Interface for database operations related to users.                                |
| `UserRepositoryImpl.java`       | Custom implementation of `UserRepository` with additional query methods.            |
| `UserRepositoryPermanentDelete.java` | Utility for permanently deleting users (bypassing soft-delete).                |
| `UserSeeder.java`              | Seeds the database with test users for development.                                |
| `UserService.java`             | Business logic for user functionalities (creation, update, role assignment, etc.). |
| `UserExceptions.java`          | Container class for user-specific custom exceptions.                              |

---

### 1.8 Security Module (`main/java/template/security`)

```mermaid
sequenceDiagram
    participant Client
    participant JwtAuthFilter
    participant UserAuthenticationProvider
    participant UserAuthenticationEntryPoint
    participant CustomAccessDeniedHandler
    participant MessageSource
    participant UserController
    participant UserService

    Client->>JwtAuthFilter: HTTP request with JWT token in Authorization header
    note right of JwtAuthFilter: Filter intercepts request
    JwtAuthFilter->>UserAuthenticationProvider: validateToken(token)
    note right of UserAuthenticationProvider: Decode and verify JWT signature
    UserAuthenticationProvider->>UserService: Optionally lookup user details in DB
    UserService-->>UserAuthenticationProvider: User information
    UserAuthenticationProvider-->>JwtAuthFilter: Return Authentication object with authorities
    alt Token invalid or missing
        JwtAuthFilter->>UserAuthenticationEntryPoint: commence(authException)
        UserAuthenticationEntryPoint->>MessageSource: Resolve auth message key
        MessageSource-->>UserAuthenticationEntryPoint: Localized auth message
        UserAuthenticationEntryPoint-->>Client: 401 Unauthorized JSON ErrorResponse
    else Token valid
        JwtAuthFilter-->>JwtAuthFilter: Set SecurityContext with Authentication
        JwtAuthFilter-->>UserController: Forward request
        alt Missing authority on protected endpoint
            UserController->>CustomAccessDeniedHandler: AccessDeniedException
            CustomAccessDeniedHandler->>MessageSource: Resolve access denied key
            MessageSource-->>CustomAccessDeniedHandler: Localized forbidden message
            CustomAccessDeniedHandler-->>Client: 403 Forbidden JSON ErrorResponse
        else Authorized
            note right of UserController: Controller handles authorized request
            UserController->>UserService: Perform business logic
            UserService-->>UserController: Return result
            UserController-->>Client: Return HTTP response
        end
    end
```

_Sequence Diagram showing JWT authentication and request handling flow._

| File                                | Description                                                        |
| ----------------------------------- | ------------------------------------------------------------------ |
| `AuthenticatedUser.java`            | Bean giving the services the authenticated user's id and permissions; `canActOn()` checks a `-self` / `-all` permission pair on a resource. |
| `CustomAccessDeniedHandler.java`    | Handles authenticated-but-forbidden requests (403) with localized error messages. |
| `JwtAuthFilter.java`                | Authentication filter that processes tokens for incoming requests. |
| `Permission.java`                   | Interface of a local permission (`getPermission()`, e.g. `item:read`). |
| `PermissionEnum.java`               | The template's local permissions (`item:*`, with `-self` / `-all` pairs for update and delete). The global ones (`user:*`) come from `spring-auth` in the JWT and are never listed locally. |
| `MainRoleEnum.java`                 | Read-only mirror of the main roles (USER, MANAGER, ADMIN) owned by `spring-auth`; not persisted, read from the JWT `mainRole` claim. |
| `LocalRole.java`                    | Interface of a local role (name, description, permissions), implemented by the application's `LocalRoleEnum`. |
| `RoleDefinitions.java`              | Interface through which the application defines the local permissions of each main role and its local roles (implemented by `app/security/AppRoleDefinitions`). |
| `Role.java`                         | Entity for a **local** role row (`roles` table); its `name` is the name of a `LocalRole`. |
| `RoleRepository.java`               | Interface for database operations related to local roles.          |
| `RoleSeeder.java`                   | Seeds the database with every local role of `RoleDefinitions` on startup. |
| `RoleService.java`                  | `GET /roles` view, and resolution of a user's local authorities (`authoritiesOf`) from `RoleDefinitions`. |
| `SecurityConfig.java`               | Security configuration defining the filter chain and access rules. |
| `SecurityExceptions.java`           | Container class for security-specific custom exceptions.           |
| `UserAuthenticationEntryPoint.java` | Handles unauthenticated access (401) with i18n-aware JSON error responses. |
| `UserAuthenticationProvider.java`   | Authentication provider for validating JWT access tokens.          |
| `WebConfig.java`                    | Web configuration, including the CORS configuration shared with `SecurityConfig` (allowed origins from `CORS_ALLOWED_ORIGINS`). |

---

### 1.9 Error and Exception Management (`main/java/template/common`)

| File                                   | Description                                                |
| -------------------------------------- | ---------------------------------------------------------- |
| `errors/ErrorResponse.java`            | Body of every error response: `timestamp`, `status`, `error`, `message`, `fieldErrors` (validation only); same as spring-auth. |
| `errors/ErrorResponseWriter.java`      | Writes an `ErrorResponse` from the security components (filter, entry point, access denied handler), in the language of the request. |
| `exceptions/AppException.java`         | Base exception carrying HTTP status for all application/domain exceptions. |
| `exceptions/AppMessageKeyException.java` | Generic exception for explicit message-key based errors with optional args. |
| `exceptions/MessageKeyProvider.java`   | Contract for exceptions exposing i18n message keys and formatting arguments. |
| `exceptions/GlobalExceptionHandler.java` | Global REST exception handler resolving message keys through `MessageSource` into an `ErrorResponse` (400/401/404/405/415/500 for Spring's own exceptions); includes validation `fieldErrors`. |

---

### 1.10 Item Module (`main/java/template/item`)

| File                        | Description                                                                |
| --------------------------- | -------------------------------------------------------------------------- |
| `Item.java`                 | Entity class representing a stock item.                                    |
| `ItemBuilder.java`          | Builder pattern implementation for creating Item objects.                  |
| `ItemController.java`       | REST endpoints for item CRUD operations guarded by Spring Security.        |
| `ItemRepository.java`       | Interface for database operations related to items.                        |
| `ItemSeeder.java`           | Seeds the database with test items for development.                        |
| `ItemService.java`          | Business logic for item functionalities.                                   |
| `ItemExceptions.java`       | Container class for item-specific custom exceptions.                       |

---

### 1.11 Localization and Messages (`main/java/template/config` + `resources/messages`)

| File / Path | Description |
| ----------- | ----------- |
| `config/LocaleConfig.java` | Registers `MessageSource`, locale resolver (default `fr-FR`), validator integration, and `lang` query-param locale switch interceptor. |
| `resources/messages/template/common/messages_{en,fr}.properties` | Generic API message keys (`error.*`, validation fallback, etc.). |
| `resources/messages/template/auth/messages_{en,fr}.properties` | Authentication and registration related messages. |
| `resources/messages/template/item/messages_{en,fr}.properties` | Item domain messages (not found, unauthorized operations). |
| `resources/messages/template/security/messages_{en,fr}.properties` | Security/authentication/authorization error messages. |
| `resources/messages/template/user/messages_{en,fr}.properties` | User domain messages (lookup, role operations, deletion). |
| `resources/messages/app/messages_{en,fr}.properties` | The application's messages (empty in the template); may also be split in per-domain sub-folders. |

> **Structure note:** Message bundles are organized per domain under `resources/messages/template/<domain>/` (template, never modified in an application) and `resources/messages/app/` (application). Every bundle under `messages/` is loaded automatically. The `app` bundles are looked up first, so an application overrides a template message by defining the same key.

```mermaid
sequenceDiagram
    participant Client
    participant Controller
    participant Service
    participant GlobalExceptionHandler
    participant MessageSource
    participant MessageBundle as messages/{app,template/<domain>}/messages_{lang}.properties

    Client->>Controller: Request with lang=fr
    Controller->>Service: Execute business action
    Service-->>Controller: Throw AppException (MessageKeyProvider)
    Controller-->>GlobalExceptionHandler: Exception bubbling
    GlobalExceptionHandler->>MessageSource: getMessage(messageKey, args, locale)
    MessageSource->>MessageBundle: Resolve key in domain bundle
    MessageBundle-->>MessageSource: Localized text
    MessageSource-->>GlobalExceptionHandler: Localized message
    GlobalExceptionHandler-->>Client: Standardized JSON error (status, message, timestamp)
```

_Sequence Diagram showing how message keys become localized API errors._

---

### 1.12 Application Package (`main/java/app`)

Everything an application adapts. See `app/app.md` for details.

| File / Path | Description |
| ----------- | ----------- |
| `security/AppRoleDefinitions.java` | Implements `RoleDefinitions`: local permissions of each main role, and the list of local roles. |
| `security/LocalRoleEnum.java` | The application's local roles (e.g. `LOCAL_MANAGER`), seeded into the `roles` table. |
| `security/AppPermissionEnum.java` | The application's own permissions (empty in the template). |
| `resources/messages/app/` | The application's messages, overriding the template's ones with the same key. |

To add a domain module, copy `template/item` into a sub-package of `app` (e.g. `app/order`), add its permissions to `AppPermissionEnum` and grant them in `AppRoleDefinitions`, then add its messages in `resources/messages/app/`.

---

## 2. Today's Branch Updates (2026-03-10)

- Introduced message-key based localization flow for exceptions across modules (`app`, `auth`, `item`, `user`, `security`) using `MessageSource`.
- Added `LocaleConfig` and domain-scoped message bundles in English/French (`messages/*/messages_en.properties`, `messages/*/messages_fr.properties`).
- Updated security error responses (`401` and `403`) to resolve localized keys in `UserAuthenticationEntryPoint` and `CustomAccessDeniedHandler`.
- Adjusted permanent local user deletion to clear `users_app_specific_roles` join-table rows before deleting user records in `UserRepositoryImpl`.
- Updated tests and API docs artifacts: `UserControllerTest`, `AuthControllerTest`, and AsciiDoc index refinements (duplicate test doc cleanup).

---

## Related Documentation

- [Project README](../README.md)
- [API documentation generation](api-documentation-generation.md)
- [API Documentation (`index.html`)](index.html)
- [Frontend Repository](../frontend/README.md)

---

**Author:** Ken D. Cacciabue
**Last Updated:** 10.03.2026
