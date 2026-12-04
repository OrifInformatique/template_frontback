package ch.sectioninformatique.template.template.security;

import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_DELETE;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_READ;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_WRITE;

import java.util.Set;

/**
 * The local roles used by the template's tests (see {@link TestRoleDefinitions}),
 * independent of the ones an application declares.
 */
public enum TestLocalRoleEnum implements LocalRole {

    /** A local role granting every item permission. */
    LOCAL_MANAGER("Example of local application role", Set.of(
            ITEM_READ,
            ITEM_WRITE,
            ITEM_UPDATE,
            ITEM_DELETE));

    private final String description;

    private final Set<Permission> permissions;

    TestLocalRoleEnum(String description, Set<Permission> permissions) {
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
