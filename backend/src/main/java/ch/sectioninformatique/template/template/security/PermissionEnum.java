package ch.sectioninformatique.template.template.security;

/**
 * Enumeration of the <b>local</b> permissions defined by the template's own
 * modules. Each permission represents a specific action that can be performed
 * on a resource. They are granted to roles by the application's
 * {@link RoleDefinitions}.
 *
 * <p>The <b>global</b> permissions (e.g. {@code user:read}) are deliberately
 * absent: they are owned by spring-auth, which grants them in the JWT
 * {@code permissions} claim, and must never be granted locally. An application
 * declares its own local permissions in a separate enum implementing
 * {@link Permission}, never here.
 */
public enum PermissionEnum implements Permission {
    ITEM_READ("item:read"),
    ITEM_WRITE("item:write"),
    ITEM_UPDATE("item:update"),
    ITEM_DELETE("item:delete");

    /** The string representation of the permission used in Spring Security */
    private final String permission;

    /**
     * Constructs a new PermissionEnum with the specified permission string.
     *
     * @param permission The string representation of the permission
     */
    PermissionEnum(String permission) {
        this.permission = permission;
    }

    /**
     * Returns the string representation of the permission.
     * This string is used by Spring Security for authorization checks.
     *
     * @return The permission string (e.g., "item:read", "item:write")
     */
    @Override
    public String getPermission() {
        return permission;
    }
}
