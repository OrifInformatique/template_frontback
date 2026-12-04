package ch.sectioninformatique.template.template.security;

/**
 * Enumeration of the <b>main roles</b>, which are defined and managed by the
 * external <b>spring-auth</b> authentication provider.
 *
 * <p>These roles are <b>not</b> persisted or managed by this application: they
 * are transmitted in the {@code mainRole} claim of the JWT issued by spring-auth.
 * This enum is only a read-only mirror of that vocabulary.
 *
 * <p>The <b>global</b> permissions of a main role (e.g. {@code user:read}) are
 * owned by spring-auth and arrive in the JWT {@code permissions} claim. The
 * <b>local</b> permissions it grants in this application are defined by the
 * application through {@link RoleDefinitions#localPermissionsOf(MainRoleEnum)},
 * and added on top of the ones from the token
 * (see {@link UserAuthenticationProvider#validateToken(String)}).
 *
 * <p>Roles local to this application are declared through
 * {@link RoleDefinitions#localRoles()} instead.
 */
public enum MainRoleEnum {

    /** Basic user role. */
    USER("Basic user role with read-only access"),

    /** Manager role with extended permissions, without deletion. */
    MANAGER("Manager role with item management, without deletion"),

    /** Administrator role with full access to resources. */
    ADMIN("Administrator role with full access to resources");

    /** Human-readable description of the role */
    private final String description;

    /**
     * Constructs a new MainRoleEnum with the specified description.
     *
     * @param description A human-readable description of the role
     */
    MainRoleEnum(String description) {
        this.description = description;
    }

    /**
     * Returns the human-readable description of the role.
     *
     * @return The role description
     */
    public String getDescription() {
        return description;
    }
}
