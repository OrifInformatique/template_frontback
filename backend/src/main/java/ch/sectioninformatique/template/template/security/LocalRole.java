package ch.sectioninformatique.template.template.security;

import java.util.Set;

/**
 * A <b>local role</b>, defined only in this application (unlike the
 * {@link MainRoleEnum main roles}, owned by spring-auth).
 *
 * <p>Local roles are declared by the application through
 * {@link RoleDefinitions#localRoles()}, usually as an enum implementing this
 * interface (see {@code app.security.LocalRoleEnum}). {@link RoleSeeder}
 * persists them in the {@code roles} table on startup, where they are assigned
 * to users as {@code appSpecificRoles}.
 */
public interface LocalRole {

    /**
     * Returns the unique name of the role, stored in the {@code roles} table
     * (e.g. {@code LOCAL_MANAGER}). Implemented for free by an enum.
     *
     * @return the role name
     */
    String name();

    /**
     * Returns the human-readable description of the role, used when seeding
     * the role into the database.
     *
     * @return the role description
     */
    String getDescription();

    /**
     * Returns the permissions granted by this role.
     *
     * @return the permissions of the role
     */
    Set<? extends Permission> getPermissions();
}
