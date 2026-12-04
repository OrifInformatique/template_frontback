# SECURITY PACKAGE

## Table of Contents
- [CustomAccessDenierHandler.java](#customaccessdenierhandlerjava)

    - [handle()](#handle)

- [JwtAuthFilter.java](#jwtauthfilterjava)

    - [doFilterInternal()](#dofilterinternal)
    - [Error Handling](#error-handling)

- [PermissionEnum.java](#permissionenumjava)
- [Role.java](#rolejava)
- [Roles and permissions: template and application](#roles-and-permissions-template-and-application)

    - [MainRoleEnum.java](#mainroleenumjava)
    - [Permission.java and LocalRole.java](#permissionjava-and-localrolejava)
    - [RoleDefinitions.java](#roledefinitionsjava)
    - [RoleService.java](#roleservicejava)

- [RoleRepository.java](#rolerepositoryjava)

    - [findByName()](#findbyname)

- [RoleSeeder.java](#roleseederjava)

    - [loadRoles()](#loadroles)

- [SecurityConfig.java](#securityconfigjava)

    - [securityFilterChain()](#securityfilterchain)
    - [CORS](#cors)
    - [Authorization](#authorization)
    - [Error Handling](#error-handling-1)

- [SecurityExceptions.java](#securityexceptionsjava)

    - [Token exceptions](#token-exceptions)
    - [Authorization exceptions](#authorization-exceptions)
    - [Authentication and configuration exceptions](#authentication-and-configuration-exceptions)

- [UserAuthenticationEntryPoint.java](#userauthenticationentrypointjava)

    - [commence()](#commence)

- [UserAuthenticationProvider.java](#userauthenticationproviderjava)

    - [init()](#init)
    - [createToken()](#createtoken)
    - [Authorities](#authorities)
    - [validateToken()](#validatetoken)
    - [Error Handling](#error-handling-2)

- [WebClientConfig.java](#webclientconfigjava)
    - [webClient()](#webclient)
- [WebConfig.java](#webconfigjava)
    - [corsFilter()](#corsfilter)
- [Tests](#tests)

## *CustomAccessDenierHandler.java*

`CustomAccessDeniedHandler` is a security component used to handle requests where an authenticated user does not have the required permissions.

It implements Spring Security's `AccessDeniedHandler` and returns an HTTP `403 FORBIDDEN` response.

### `handle()`

Handles `AccessDeniedException` when access to a protected resource is denied.

It answers HTTP `403 FORBIDDEN` with the standard error body (`ErrorResponse`)
and the `error.accessDenied` message, written by `ErrorResponseWriter` in the
language of the request.

Note: the `@PreAuthorize` checks of the controllers throw their
`AccessDeniedException` inside Spring MVC, where `GlobalExceptionHandler`
answers it with the same body and message.


---

## *JwtAuthFilter.java*

`JwtAuthFilter` is a Spring Security filter responsible for validating JWT authentication tokens in incoming HTTP requests.

It extends `OncePerRequestFilter`, ensuring that the filter is executed once per request.

It contains :

* `doFilterInternal()`,
* `userAuthenticationProvider`,
* `errorResponseWriter`

### `doFilterInternal()`

Processes each incoming request and checks its `Authorization` header.

If the header contains a `Bearer` token, it uses `UserAuthenticationProvider` to validate the JWT and set the authenticated user in Spring Security's `SecurityContext`.

If the token is invalid, expired, malformed, or has an invalid signature or type, the security context is cleared and an HTTP `401 UNAUTHORIZED` response is returned.

If the `Authorization` header is malformed, an error response is also returned.

If no authentication error occurs, the request continues through the filter chain.

### Error handling

Different JWT errors are handled separately so that the application can return
the corresponding translated error message (`security.jwt.expired`,
`security.jwt.invalidSignature`, `security.jwt.malformed`...).

They are answered with HTTP `401 UNAUTHORIZED` and the standard error body
(`ErrorResponse`), written by `ErrorResponseWriter` in the language of the
request (`lang` parameter, otherwise `Accept-Language`).


---

## *PermissionEnum.java*

`PermissionEnum` is an enumeration that defines the **local** permissions of the template's modules.

Each permission represents an action that can be performed on items.

The **global** permissions (`user:read`, `user:write`, `user:update`, `user:delete`) are not listed here: they are owned by spring-auth, arrive in the JWT `permissions` claim, and must never be granted locally.

It contains :

* `ITEM_READ`,
* `ITEM_WRITE`,
* `ITEM_UPDATE`,
* `ITEM_DELETE`

Each enum value has a corresponding permission string, such as `item:update`.

The `getPermission()` method returns this string so it can be used by Spring Security for authorization checks.

These permissions are used together with user roles to control access to different operations in the application.


---

## *Role.java*

`Role` is a JPA Entity class that represents a **local** role in the database (`roles` table). The main roles owned by `spring-auth` are not persisted here.

It stores information about the role, including its name, description, timestamps, and the users assigned to it.

It contains :

* `id`,
* `name`,
* `description`,
* `createdAt`,
* `updatedAt`,
* `usersAppSpecifique`

The `name` field is a plain string: the name of a `LocalRole` declared by the application (see [RoleDefinitions.java](#roledefinitionsjava)), e.g. `LOCAL_MANAGER`.

> On a database created before `name` became a string, the column is still a MariaDB `ENUM`, which refuses new role names. Convert it once with `ALTER TABLE roles MODIFY name VARCHAR(255) NOT NULL;`.

`usersAppSpecifique` represents users who have this role as an application-specific role through a many-to-many relationship. It uses `@JsonIgnore` to prevent the users from being included when the role is converted to JSON.

`createdAt` and `updatedAt` are automatically managed by Hibernate to track when the role was created and last modified.

`@Getter` and `@Setter` from Lombok automatically generate the getters and setters for the class.


---

## Roles and permissions: template and application

Roles come in two kinds: the **main roles**, owned by `spring-auth`, and the **local roles**, defined only in this application.

The template never references the application's roles or permissions directly. It reads them through the `RoleDefinitions` interface, implemented by the application in the `app.security` package:

| Template (`template.security`) | Application (`app.security`) |
|---|---|
| `Permission` (interface) | `AppPermissionEnum`: the application's own permissions |
| `PermissionEnum`: the template's local permissions (`item:*`) | |
| `MainRoleEnum`: the main roles (`USER`, `MANAGER`, `ADMIN`) | |
| `LocalRole` (interface) | `LocalRoleEnum`: the local roles (e.g. `LOCAL_MANAGER`) |
| `RoleDefinitions` (interface) | `AppRoleDefinitions`: the local permissions of each main role, and the list of local roles |

The test `TemplateArchitectureTest` checks that no template class depends on the application.

### *MainRoleEnum.java*

`MainRoleEnum` mirrors the **main roles** owned by the `spring-auth` application (`USER`, `MANAGER`, `ADMIN`). They arrive in the JWT `mainRole` claim and are not persisted in the `roles` table.

Their **global** permissions (e.g. `user:read`) are granted by `spring-auth` in the JWT `permissions` claim. The **local** permissions they get in this application are defined by `AppRoleDefinitions`.

### *Permission.java* and *LocalRole.java*

`Permission` is implemented by every enum of local permissions: `PermissionEnum` (template) and `AppPermissionEnum` (application). Its `getPermission()` method returns the string checked by `@PreAuthorize("hasAuthority('...')")`.

`LocalRole` is implemented by the application's `LocalRoleEnum`. A local role has a name, a description and a set of permissions.

### *RoleDefinitions.java*

`RoleDefinitions` is the extension point through which the application defines its roles:

* `localPermissionsOf(MainRoleEnum)` → the local permissions granted by a main role,
* `localRoles()` → every local role, seeded into the `roles` table by `RoleSeeder`,
* `findLocalRole(String)` → a local role by its name.

In the application, `AppRoleDefinitions` grants by default:

* `USER` → can read items,
* `MANAGER` → can read, create, and update items,
* `ADMIN` → has all item permissions, including deletion,

and declares the local role `LOCAL_MANAGER`, which has all item permissions.

### *RoleService.java*

`RoleService` resolves roles through `RoleDefinitions`:

* `getRoles(RoleScope)` → the roles returned by `GET /roles`, with their local permissions,
* `findByName(String)` → a persisted local role by its name,
* `authoritiesOf(User)` → the **local** authorities of a user: `ROLE_<main role>` and the local permissions of the main role, plus `ROLE_<local role>` and the permissions of each app-specific role,
* `authoritiesOf(MainRoleEnum)` → the local authorities of a main role.

A role still persisted in the `roles` table but no longer declared by `RoleDefinitions` grants no authority.

These authorities are used by Spring Security to control access to protected endpoints.


---

## *RoleRepository.java*

`RoleRepository` is a repository interface used to access and manage `Role` entities in the database.

It extends `CrudRepository<Role, Long>`, which provides basic CRUD operations such as creating, finding, updating, and deleting roles.

It contains :

* `findByName()`

### `findByName()`

Finds a local role using its name (e.g. `LOCAL_MANAGER`).

It returns an `Optional<Role>`, which means the role may or may not exist in the database.

Spring Data JPA automatically creates the implementation of this repository and generates the query based on the method name.


---

## *RoleSeeder.java*

`RoleSeeder` is a seeder class used to initialize the database with the application's local roles.

It implements `ApplicationListener<ContextRefreshedEvent>`, so the roles are checked and created when the Spring application context is refreshed.

It contains :

* `roleRepository`,
* `roleDefinitions`,
* `onApplicationEvent()`,
* `loadRoles()`

### `loadRoles()`

Creates every local role declared by `RoleDefinitions.localRoles()` (e.g. `LOCAL_MANAGER`) that does not already exist in the database, with the description carried by the role.

If a role already exists, it is not created again. The main roles are owned by `spring-auth` and are never seeded here.


---

## *SecurityConfig.java*

`SecurityConfig` is the main Spring Security configuration class for the application.

It configures authentication, authorization, JWT authentication, CORS, sessions, and security error handling.

It contains :

* `securityFilterChain()`,
* `userAuthenticationEntryPoint`,
* `accessDeniedHandler`,
* `jwtAuthFilter`

### `securityFilterChain()`

Configures the application's Spring Security filter chain.

It adds `JwtAuthFilter` before Spring Security's `BasicAuthenticationFilter` so that JWT tokens are validated before protected requests are processed.

CSRF protection is disabled because the application uses a stateless API for its authentication requests.

The session policy is set to `ALWAYS` because the OAuth2 login flow uses the HTTP session to store authentication information.

The security context, however, is never stored in the session: it is kept for the current request only (`RequestAttributeSecurityContextRepository`). Every request is authenticated by its own JWT, so the `JSESSIONID` cookie alone never authenticates a request.

### CORS

The filter chain uses the `corsConfigurationSource` bean defined in `WebConfig` (see [corsFilter()](#corsfilter)), so the CORS filter and Spring Security apply the same configuration.

### Authorization

The following endpoints are accessible without authentication :

* `/error`,
* `POST /auth/login`,
* `POST /auth/refresh`,
* `GET /oauth2/login/azure`, `GET /oauth2/callback` and `POST /oauth2/token` (Azure login, before any access token exists),
* all `OPTIONS` requests.

All other requests require the user to be authenticated.

### Error handling

`UserAuthenticationEntryPoint` handles unauthenticated requests, while `CustomAccessDeniedHandler` handles requests where an authenticated user does not have sufficient permissions.

`@EnableMethodSecurity` also enables annotations such as `@PreAuthorize` on controllers and services.


---

## *SecurityExceptions.java*

`SecurityExceptions` is a container class for security-related exceptions.

This class groups all security-specific exceptions as static inner classes.

It contains :

* `InvalidTokenException`,
* `InvalidRefreshTokenException`,
* `JwtVerificationException`,
* `JwtTokenExpiredException`,
* `InvalidJwtSignatureException`,
* `MalformedJwtException`,
* `InvalidTokenTypeException`,
* `AuthenticationRequiredException`,
* `MissingAuthorizationHeaderException`,
* `InvalidAuthorizationHeaderException`,
* `AccessDeniedException`,
* `InsufficientRoleException`,
* `InsufficientPermissionException`,
* `InvalidSecurityContextException`,
* `TokenCreationException`,
* `SecurityConfigurationException`,
* `CorsViolationException`,
* `InvalidSessionException`,
* `AuthenticationProviderException`

Each exception extends `AppException` and implements `MessageKeyProvider`, allowing it to define an HTTP status and a localized message key.

### Token exceptions

`InvalidTokenException` and `InvalidRefreshTokenException` handle invalid or expired authentication and refresh tokens.

`JwtVerificationException`, `JwtTokenExpiredException`, `InvalidJwtSignatureException`, `MalformedJwtException`, and `InvalidTokenTypeException` handle different JWT validation errors.

### Authorization exceptions

`AccessDeniedException` is used when access to a resource is denied.

`InsufficientRoleException` and `InsufficientPermissionException` are used when a user does not have the required role or permission.

These exceptions can provide the required role or permission as a message argument.

### Authentication and configuration exceptions

`AuthenticationRequiredException` and the authorization header exceptions handle missing or invalid authentication information.

`InvalidSecurityContextException` handles an invalid security context.

`TokenCreationException`, `SecurityConfigurationException`, and `AuthenticationProviderException` handle errors related to token creation, security configuration, and the authentication provider.

`CorsViolationException` handles CORS-related security violations, while `InvalidSessionException` handles invalid or expired sessions.

The exceptions use HTTP statuses such as `401 UNAUTHORIZED`, `403 FORBIDDEN`, `400 BAD_REQUEST`, and `500 INTERNAL_SERVER_ERROR` depending on the type of error.


---

## *UserAuthenticationEntryPoint.java*

`UserAuthenticationEntryPoint` is a Spring Security component used to handle requests from unauthenticated users.

It implements `AuthenticationEntryPoint` and returns a JSON response with HTTP status `401 UNAUTHORIZED`.

It contains :

* `commence()`,
* `errorResponseWriter`

### `commence()`

Handles authentication failures when an unauthenticated user tries to access a protected resource.

It answers HTTP `401 UNAUTHORIZED` with the standard error body (`ErrorResponse`)
and the `security.auth.missingOrInvalidToken` message, written by
`ErrorResponseWriter` in the language of the request.


---

## *UserAuthenticationProvider.java*

`UserAuthenticationProvider` is a Spring Security component responsible for creating and validating JWT authentication tokens.

It uses `UserService` to retrieve or create users and to synchronize their roles with the information contained in the token, and `RoleService` to resolve their local authorities.

It contains :

* `init()`,
* `createToken()`,
* `validateToken()`

### `init()`

Encodes the JWT secret key after dependency injection.

The secret key is provided through the `SECURITY_JWT_TOKEN_SECRET_KEY` configuration property.

### `createToken()`

Creates a JWT token containing information about the user.

The token contains :

* user login,
* first name,
* last name,
* main role,
* application-specific roles,
* issue time,
* expiration time.

The token is valid for **1 hour** and is signed using the configured secret key.

### Authorities

The authorities of an authenticated user are the union of:

* the global permissions granted by `spring-auth` in the token `permissions` claim,
* the local authorities of the user's main role and app-specific roles, resolved by `RoleService.authoritiesOf(User)` from the application's `RoleDefinitions`.

### `validateToken()`

Validates a JWT token by checking its signature and expiration.

It also checks the token type when the `typ` claim is present.

After validation, the user information is extracted from the token and converted into a `UserDto`.

`UserService` is then used to retrieve or create the local user and update their main role.

The user's roles are converted into Spring Security authorities before creating the `Authentication` object.

### Error handling

Different JWT validation errors are converted into the corresponding `SecurityExceptions`:

* expired token → `JwtTokenExpiredException`,
* invalid signature → `InvalidJwtSignatureException`,
* verification failure → `JwtVerificationException`,
* malformed token → `MalformedJwtException`,
* invalid token type → `InvalidTokenTypeException`,
* other token errors → `InvalidTokenException`.


---

## *WebClientConfig.java*

`WebClientConfig` is a configuration class used to configure a Spring `WebClient`.

It contains :

* `webClient()`

### `webClient()`

Creates and provides a `WebClient` bean that can be injected into other components of the application.

The `WebClient` is configured with the base URL `http://host.docker.internal:8080`, which is used as the default address for outgoing HTTP requests.

This `WebClient` can be used by services such as `AuthClient` to communicate with external APIs.


---

## *WebConfig.java*

`WebConfig` is a configuration class used to configure web-related settings for the application.

It configures CORS and registers a CORS filter that runs before the Spring Security filters.

It contains :

* `corsConfigurationSource()`,
* `corsFilter()`,
* `MAX_AGE`,
* `CORS_FILTER_ORDER`

### `corsFilter()`

Creates the application's CORS filter, which applies the `corsConfigurationSource()` bean. Spring Security uses the same bean (see [CORS](#cors)).

It allows requests from the origins listed in the `CORS_ALLOWED_ORIGINS` environment variable (comma-separated, set in `.env`). When the variable is missing or empty, it allows the local dev servers :

* `http://localhost:8080`,
* `http://localhost:3000`,
* `http://localhost:4000`

In production, set `CORS_ALLOWED_ORIGINS` to the frontend URL(s).

It allows the following HTTP methods :

* `GET`,
* `POST`,
* `PUT`,
* `DELETE`,
* `OPTIONS`

It also allows the `Authorization`, `Content-Type`, and `Accept` headers and supports credentials.

The CORS preflight response is cached for **3600 seconds**.

The filter is registered with order `-102` so that it runs before the Spring Security filter chain.

`@EnableWebMvc` enables Spring MVC configuration for the application.


---

## Tests

* `RoleServiceTest` → authorities and `GET /roles` view resolved from the role definitions.
* `CorsConfigTest` → allowed origins, default and from `CORS_ALLOWED_ORIGINS`.
* `SecurityConfigTest`, `RoleControllerTest`, `UserAuthenticationProviderTest`.

The template's tests use their own `TestRoleDefinitions` (a `@Primary` bean, with the `TestLocalRoleEnum` roles) instead of the application's `AppRoleDefinitions`, so they keep passing whatever roles an application defines.
