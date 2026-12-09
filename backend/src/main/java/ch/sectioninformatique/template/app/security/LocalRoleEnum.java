package ch.sectioninformatique.template.app.security;

import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_DELETE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_READ;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_WRITE;

import java.util.Set;

import ch.sectioninformatique.template.template.security.LocalRole;
import ch.sectioninformatique.template.template.security.MainRoleEnum;
import ch.sectioninformatique.template.template.security.Permission;

/**
 * Enumeration of the <b>local roles</b>, which are defined only in this
 * application.
 *
 * <p>Unlike the {@link MainRoleEnum main roles} (owned by the external
 * spring-auth service), local roles are persisted in the {@code roles} table
 * (seeded on startup by the template's {@code RoleSeeder}), exposed by
 * {@code GET /roles}, and assigned to users as {@code appSpecificRoles}. They
 * never leave this application.
 *
 * <p>To add a new local role, add a constant here with its description and
 * permissions; it is persisted automatically on startup. On an existing
 * database, the {@code roles.name} column must be a {@code VARCHAR} (not an
 * {@code ENUM}) to accept new names.
 */
public enum LocalRoleEnum implements LocalRole {

    /**
     * Example of a local application role which is specific to this app and is not
     * transmitted from the spring-auth application.
     */
    LOCAL_MANAGER("Example of local application role", Set.of(
            ITEM_READ,
            ITEM_WRITE,
            ITEM_UPDATE_SELF,
            ITEM_DELETE_SELF));

    /** Human-readable description, used when seeding the role into the database */
    private final String description;

    /** Set of permissions associated with this role */
    private final Set<Permission> permissions;

    /**
     * Constructs a new LocalRoleEnum with the specified description and permissions.
     *
     * @param description A human-readable description of the role
     * @param permissions The set of permissions to be associated with this role
     */
    LocalRoleEnum(String description, Set<Permission> permissions) {
        this.description = description;
        this.permissions = permissions;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public Set<Permission> getPermissions() {
        return permissions;
    }
}
