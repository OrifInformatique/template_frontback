package ch.sectioninformatique.template.app.security;

import ch.sectioninformatique.template.template.security.Permission;

/**
 * Enumeration of the permissions specific to this application.
 *
 * <p>Add a constant here for each permission of the application's own modules
 * (e.g. {@code ORDER_READ("order:read")}), then grant it to roles in
 * {@link AppRoleDefinitions} and {@link LocalRoleEnum}. Check it in the
 * controllers with {@code @PreAuthorize("hasAuthority('order:read')")}.
 *
 * <p>The permissions of the template's modules (e.g. {@code item:*}) are
 * listed in the template's
 * {@link ch.sectioninformatique.template.template.security.PermissionEnum}.
 */
public enum AppPermissionEnum implements Permission {

    // ORDER_READ("order:read"),
    ;

    /** The string representation of the permission used in Spring Security */
    private final String permission;

    /**
     * Constructs a new AppPermissionEnum with the specified permission string.
     *
     * @param permission The string representation of the permission
     */
    AppPermissionEnum(String permission) {
        this.permission = permission;
    }

    @Override
    public String getPermission() {
        return permission;
    }
}
