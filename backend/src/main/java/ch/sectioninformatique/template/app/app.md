# APP PACKAGE

The `app` package holds everything an application forked from this template adapts. The `template` package, on the other hand, is never modified in an application: it is updated from the template.

The template never depends on the `app` package (checked by `TemplateArchitectureTest`). When the template needs something from the application, it declares an interface that the application implements here.

## Table of Contents
- [security](#security)

    - [AppRoleDefinitions.java](#approledefinitionsjava)
    - [LocalRoleEnum.java](#localroleenumjava)
    - [AppPermissionEnum.java](#apppermissionenumjava)

- [Adding a domain module](#adding-a-domain-module)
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


## Adding a domain module

Copy the template's `item` module (see `template/item/item.md`) into a new sub-package of `app` (e.g. `app/order`), then :

1. add its permissions to `AppPermissionEnum` and grant them in `AppRoleDefinitions` and `LocalRoleEnum`,
2. add its messages in `resources/messages/app/` (see below),
3. add its top-level path to the frontend dev server proxy (`pathFilter` in `frontend/webpack.config.js`).


## Messages

The application's messages go in `resources/messages/app/messages_{en,fr}.properties`, or in per-domain sub-folders (e.g. `messages/app/order/messages_en.properties`). Every bundle under `messages/` is loaded automatically.

A key also defined by the template (`messages/template/...`) takes the value given in `messages/app/`: this is how an application adapts a template message without modifying the template's files.
