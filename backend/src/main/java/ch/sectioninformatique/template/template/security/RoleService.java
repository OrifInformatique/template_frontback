package ch.sectioninformatique.template.template.security;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;

import ch.sectioninformatique.template.template.user.User;

/**
 * Service layer for role-related operations.
 * Provides a clear boundary between controller logic and repository access,
 * and resolves the local authorities of a user from the application's
 * {@link RoleDefinitions}.
 */
@Service
public class RoleService {

    /** Prefix of the role authorities (e.g. {@code ROLE_ADMIN}) */
    private static final String ROLE_PREFIX = "ROLE_";

    private final RoleRepository roleRepository;

    /** The application's role definitions */
    private final RoleDefinitions roleDefinitions;

    public RoleService(RoleRepository roleRepository, RoleDefinitions roleDefinitions) {
        this.roleRepository = roleRepository;
        this.roleDefinitions = roleDefinitions;
    }

    /**
     * Returns the roles matching the requested {@link RoleScope}:
     * <ul>
     *   <li>{@link RoleScope#LOCAL} - the roles persisted in the {@code roles} table</li>
     *   <li>{@link RoleScope#MAIN} - the roles mirrored from spring-auth ({@link MainRoleEnum})</li>
     *   <li>{@link RoleScope#ALL} - both, main roles first</li>
     * </ul>
     *
     * @param scope which roles to return
     * @return the matching roles as {@link RoleDto}
     */
    public List<RoleDto> getRoles(RoleScope scope) {
        List<RoleDto> roles = new ArrayList<>();

        if (scope == RoleScope.MAIN || scope == RoleScope.ALL) {
            for (MainRoleEnum mainRole : MainRoleEnum.values()) {
                roles.add(RoleDto.ofMain(mainRole, roleDefinitions.localPermissionsOf(mainRole)));
            }
        }

        if (scope == RoleScope.LOCAL || scope == RoleScope.ALL) {
            roleRepository.findAll().forEach(role -> roles.add(RoleDto.ofLocal(role, localPermissionsOf(role))));
        }

        return roles;
    }

    /**
     * Finds a local role by its name.
     *
     * @param name the local role name (e.g. LOCAL_MANAGER)
     * @return Optional containing the Role if found
     */
    public Optional<Role> findByName(String name) {
        return roleRepository.findByName(name);
    }

    /**
     * Returns the <b>local</b> authorities of a user: those of its main role
     * and those of each of its app-specific roles. Each role yields its
     * {@code ROLE_*} authority plus its local permissions. The global
     * permissions granted by spring-auth (JWT {@code permissions} claim) are
     * not included.
     *
     * <p>A role persisted in the {@code roles} table but no longer declared by
     * the application's {@link RoleDefinitions} grants nothing.
     *
     * @param user the local user
     * @return the user's local authorities
     */
    public Set<GrantedAuthority> authoritiesOf(User user) {
        Set<GrantedAuthority> authorities = new HashSet<>();
        if (user.getMainRole() != null) {
            authorities.addAll(authoritiesOf(user.getMainRole()));
        }
        if (user.getAppSpecificRoles() != null) {
            for (Role role : user.getAppSpecificRoles()) {
                roleDefinitions.findLocalRole(role.getName()).ifPresent(localRole -> {
                    authorities.add(new SimpleGrantedAuthority(ROLE_PREFIX + localRole.name()));
                    addPermissions(authorities, localRole.getPermissions());
                });
            }
        }
        return authorities;
    }

    /**
     * Returns the local authorities of a main role: {@code ROLE_*} plus the
     * local permissions the application grants to it.
     *
     * @param mainRole the main role
     * @return the main role's local authorities
     */
    public Set<GrantedAuthority> authoritiesOf(MainRoleEnum mainRole) {
        Set<GrantedAuthority> authorities = new HashSet<>();
        authorities.add(new SimpleGrantedAuthority(ROLE_PREFIX + mainRole.name()));
        addPermissions(authorities, roleDefinitions.localPermissionsOf(mainRole));
        return authorities;
    }

    private Set<? extends Permission> localPermissionsOf(Role role) {
        return roleDefinitions.findLocalRole(role.getName())
                .<Set<? extends Permission>>map(LocalRole::getPermissions)
                .orElse(Set.of());
    }

    private static void addPermissions(Set<GrantedAuthority> authorities, Set<? extends Permission> permissions) {
        permissions.forEach(permission -> authorities.add(new SimpleGrantedAuthority(permission.getPermission())));
    }
}
