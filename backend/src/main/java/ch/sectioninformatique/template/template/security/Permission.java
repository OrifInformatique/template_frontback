package ch.sectioninformatique.template.template.security;

/**
 * A permission granted locally by this application (e.g. {@code item:read}).
 *
 * <p>The template's own permissions are listed in {@link PermissionEnum}; an
 * application adds its own in an enum implementing this interface (see
 * {@code app.security.AppPermissionEnum}). Both kinds can be granted to the
 * main roles and to the local roles through {@link RoleDefinitions}.
 */
public interface Permission {

    /**
     * Returns the string representation of the permission, used by Spring
     * Security for authorization checks (e.g. {@code hasAuthority('item:read')}).
     *
     * @return the permission string (e.g. {@code "item:read"})
     */
    String getPermission();
}
