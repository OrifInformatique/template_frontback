package ch.sectioninformatique.template.template.security;

import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_DELETE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_READ;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_WRITE;

import java.util.Set;

/**
 * The local roles used by the template's tests (see {@link TestRoleDefinitions}),
 * independent of the ones an application declares.
 */
public enum TestLocalRoleEnum implements LocalRole {

    /** A local role managing its own items. */
    LOCAL_MANAGER("Example of local application role", Set.of(
            ITEM_READ,
            ITEM_WRITE,
            ITEM_UPDATE_SELF,
            ITEM_DELETE_SELF));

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
