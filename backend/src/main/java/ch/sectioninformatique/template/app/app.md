# APP PACKAGE

The `app` package holds everything an application forked from this template adapts. The `template` package, on the other hand, is never modified in an application: it is updated from the template.

The template never depends on the `app` package (checked by `TemplateArchitectureTest`). When the template needs something from the application, it declares an interface that the application implements here.

## Table of Contents
- [security](#security)

    - [AppRoleDefinitions.java](#approledefinitionsjava)
    - [LocalRoleEnum.java](#localroleenumjava)
    - [AppPermissionEnum.java](#apppermissionenumjava)

- [Adding a domain module](#adding-a-domain-module)
- [Database migrations](#database-migrations)
- [Messages](#messages)


## security

### *AppRoleDefinitions.java*

`AppRoleDefinitions` implements the template's `RoleDefinitions` interface. It defines :

* the **local** permissions granted by each main role (`USER`, `MANAGER`, `ADMIN`, owned by `spring-auth`). Their **global** permissions (e.g. `user:read`) come from `spring-auth` in the JWT and must not be repeated here;
* the list of local roles, taken from `LocalRoleEnum`.

### *LocalRoleEnum.java*

`LocalRoleEnum` declares the **local roles**, which exist only in this application (e.g. `LOCAL_MANAGER`). Each one has a description and a set of permissions. They are seeded into the `roles` table on startup and assigned to users as `appSpecificRoles`.

To add a local role, add a constant here.

### *AppPermissionEnum.java*

`AppPermissionEnum` declares the permissions of the application's own modules (e.g. `ORDER_READ("order:read")`). It is empty in the template.

The permissions can then be granted to roles in `AppRoleDefinitions` and `LocalRoleEnum`, together with the template's permissions (`PermissionEnum`, e.g. `ITEM_READ`), and checked in the controllers with `@PreAuthorize("hasAuthority('order:read')")`.

For actions on owned resources, follow the `item` module: a `-self` / `-all` pair
(e.g. `ORDER_UPDATE_SELF("order:update-self")`, `ORDER_UPDATE_ALL("order:update-all")`),
required by the controller with `hasAnyAuthority(...)` and checked on the resource
by the service with `AuthenticatedUser.canActOn()`.


## Adding a domain module

Copy the template's `item` module (see `template/item/item.md`) into a new sub-package of `app` (e.g. `app/order`), then :

1. add its permissions to `AppPermissionEnum` and grant them in `AppRoleDefinitions` and `LocalRoleEnum`,
2. add its messages in `resources/messages/app/` (see below),
3. add its top-level path to the frontend dev server proxy (`pathFilter` in `frontend/webpack.config.js`).
4. add a Flyway migration creating its tables (see below).

## Database migrations

The schema is managed by Flyway, Hibernate only validates it. The application's migrations go in `resources/db/migration/app`, numbered from `V1000` (e.g. `V1000__create_orders.sql`): versions `V1` to `V999` are reserved for the template's migrations (`resources/db/migration/template`), which are applied even when they come after the application's ones (`spring.flyway.out-of-order=true`). Never modify a migration once it has been applied: add a new one.


## Messages

The application's messages go in `resources/messages/app/messages_{en,fr}.properties`, or in per-domain sub-folders (e.g. `messages/app/order/messages_en.properties`). Every bundle under `messages/` is loaded automatically.

A key also defined by the template (`messages/template/...`) takes the value given in `messages/app/`: this is how an application adapts a template message without modifying the template's files.
