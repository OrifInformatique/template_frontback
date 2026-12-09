package ch.sectioninformatique.template.app.security;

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

import org.springframework.stereotype.Component;

import ch.sectioninformatique.template.template.security.LocalRole;
import ch.sectioninformatique.template.template.security.MainRoleEnum;
import ch.sectioninformatique.template.template.security.Permission;
import ch.sectioninformatique.template.template.security.RoleDefinitions;

/**
 * The roles of this application and the <b>local</b> permissions they grant,
 * read by the template through the {@link RoleDefinitions} interface.
 *
 * <p>Adapt it to the application:
 * <ul>
 *   <li>grant each main role (owned by spring-auth) its local permissions in
 *       {@link #MAIN_ROLE_PERMISSIONS}; its global permissions (e.g.
 *       {@code user:*}) come from spring-auth and must not be repeated here;</li>
 *   <li>declare the local roles in {@link LocalRoleEnum}.</li>
 * </ul>
 * Permissions may come from the template's
 * {@link ch.sectioninformatique.template.template.security.PermissionEnum}
 * or from the application's {@link AppPermissionEnum}.
 */
@Component
public class AppRoleDefinitions implements RoleDefinitions {

    /** The local permissions granted by each main role */
    private static final Map<MainRoleEnum, Set<Permission>> MAIN_ROLE_PERMISSIONS = new EnumMap<>(Map.of(
            // Read access to items
            MainRoleEnum.USER, Set.of(
                    ITEM_READ),
            // Creates items, updates, deletes and restores their own
            MainRoleEnum.MANAGER, Set.of(
                    ITEM_READ,
                    ITEM_WRITE,
                    ITEM_UPDATE_SELF,
                    ITEM_DELETE_SELF),
            // Full access to every item
            MainRoleEnum.ADMIN, Set.of(
                    ITEM_READ,
                    ITEM_WRITE,
                    ITEM_UPDATE_ALL,
                    ITEM_DELETE_ALL)));

    @Override
    public Set<Permission> localPermissionsOf(MainRoleEnum mainRole) {
        return MAIN_ROLE_PERMISSIONS.getOrDefault(mainRole, Set.of());
    }

    @Override
    public Collection<? extends LocalRole> localRoles() {
        return List.of(LocalRoleEnum.values());
    }
}
