package ch.sectioninformatique.template.template.security;

import java.util.List;
import java.util.Set;

/**
 * Uniform view of a role for the {@code GET /roles} endpoint, covering both the
 * local roles persisted in the {@code roles} table and the main roles mirrored
 * from spring-auth (which have no database row).
 *
 * @param id          the database id, or {@code null} for a main role
 * @param name        the role name (e.g. {@code ADMIN})
 * @param description a human-readable description
 * @param type        {@code "MAIN"} for a spring-auth role, {@code "LOCAL"} for an app role
 * @param permissions the permission strings granted by the role (e.g. {@code item:read}), sorted
 */
public record RoleDto(
        Long id,
        String name,
        String description,
        String type,
        List<String> permissions) {

    /**
     * Builds a DTO for a main role owned by spring-auth.
     *
     * @param role        the main role
     * @param permissions its local permissions in this application
     * @return the DTO
     */
    public static RoleDto ofMain(MainRoleEnum role, Set<? extends Permission> permissions) {
        return new RoleDto(null, role.name(), role.getDescription(), "MAIN",
                permissionStrings(permissions));
    }

    /**
     * Builds a DTO for a local role persisted in the {@code roles} table.
     *
     * @param role        the persisted role
     * @param permissions the permissions of the matching {@link LocalRole}
     * @return the DTO
     */
    public static RoleDto ofLocal(Role role, Set<? extends Permission> permissions) {
        return new RoleDto(role.getId(), role.getName(), role.getDescription(), "LOCAL",
                permissionStrings(permissions));
    }

    private static List<String> permissionStrings(Set<? extends Permission> permissions) {
        return permissions.stream()
                .map(Permission::getPermission)
                .sorted()
                .toList();
    }
}
