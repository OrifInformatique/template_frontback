package ch.sectioninformatique.template.template.security;

import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_DELETE_ALL;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_DELETE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_READ;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_ALL;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_SELF;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_WRITE;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * The role definitions used by the template's tests.
 *
 * <p>Being {@link Primary}, this bean replaces the application's own
 * {@link RoleDefinitions} in the test context, so that the template's tests
 * keep passing whatever roles and permissions an application defines.
 */
@Component
@Primary
public class TestRoleDefinitions implements RoleDefinitions {

    private static final Map<MainRoleEnum, Set<Permission>> MAIN_ROLE_PERMISSIONS = new EnumMap<>(Map.of(
            MainRoleEnum.USER, Set.of(ITEM_READ),
            MainRoleEnum.MANAGER, Set.of(ITEM_READ, ITEM_WRITE, ITEM_UPDATE_SELF, ITEM_DELETE_SELF),
            MainRoleEnum.ADMIN, Set.of(ITEM_READ, ITEM_WRITE, ITEM_UPDATE_ALL, ITEM_DELETE_ALL)));

    @Override
    public Set<Permission> localPermissionsOf(MainRoleEnum mainRole) {
        return MAIN_ROLE_PERMISSIONS.getOrDefault(mainRole, Set.of());
    }

    @Override
    public Collection<? extends LocalRole> localRoles() {
        return List.of(TestLocalRoleEnum.values());
    }
}
