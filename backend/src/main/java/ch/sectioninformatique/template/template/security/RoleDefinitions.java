package ch.sectioninformatique.template.template.security;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * Extension point through which the application defines its roles and the
 * local permissions they grant.
 *
 * <p>The template never references the application's roles or permissions
 * directly: it reads them through the single bean implementing this interface,
 * provided by the application (see {@code app.security.AppRoleDefinitions}).
 */
public interface RoleDefinitions {

    /**
     * Returns the <b>local</b> permissions granted by a main role in this
     * application. The <b>global</b> permissions of the main role come from
     * spring-auth in the JWT {@code permissions} claim and must not be repeated
     * here.
     *
     * @param mainRole the main role
     * @return its local permissions, empty if it has none
     */
    Set<? extends Permission> localPermissionsOf(MainRoleEnum mainRole);

    /**
     * Returns every local role of this application. Each one is seeded into
     * the {@code roles} table on startup by {@link RoleSeeder}.
     *
     * @return the local roles
     */
    Collection<? extends LocalRole> localRoles();

    /**
     * Finds a local role by its name.
     *
     * @param name the role name (e.g. {@code LOCAL_MANAGER})
     * @return the matching local role, empty if none has this name
     */
    default Optional<LocalRole> findLocalRole(String name) {
        return localRoles().stream()
                .filter(role -> role.name().equals(name))
                .map(LocalRole.class::cast)
                .findFirst();
    }
}
