package ch.sectioninformatique.template.template.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;

import ch.sectioninformatique.template.template.user.User;

/**
 * Unit tests for {@link RoleService}: resolution of the local authorities and
 * of the {@code GET /roles} view from the {@link RoleDefinitions}.
 */
@ExtendWith(MockitoExtension.class)
class RoleServiceTest {

    @Mock
    private RoleRepository roleRepository;

    private RoleService roleService;

    @BeforeEach
    void setUp() {
        roleService = new RoleService(roleRepository, new TestRoleDefinitions());
    }

    private static Set<String> names(Set<GrantedAuthority> authorities) {
        return authorities.stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }

    private static Role role(String name) {
        Role role = new Role();
        role.setName(name);
        role.setDescription(name);
        return role;
    }

    /**
     * A main role yields ROLE_* plus its local permissions only: the global
     * spring-auth permissions (user:*) come from the token, not from here.
     */
    @Test
    void authoritiesOfMainRole_returnsRoleAndLocalPermissions() {
        assertEquals(Set.of("ROLE_USER", "item:read"), names(roleService.authoritiesOf(MainRoleEnum.USER)));
    }

    /** A user gets the authorities of its main role and of its app-specific roles. */
    @Test
    void authoritiesOfUser_mergesMainAndAppSpecificRoles() {
        User user = User.builder()
                .mainRole(MainRoleEnum.USER)
                .appSpecificRoles(Set.of(role(TestLocalRoleEnum.LOCAL_MANAGER.name())))
                .build();

        assertEquals(Set.of("ROLE_USER", "ROLE_LOCAL_MANAGER",
                "item:read", "item:write", "item:update-self", "item:delete-self"),
                names(roleService.authoritiesOf(user)));
    }

    /** A persisted role no longer declared by the role definitions grants nothing. */
    @Test
    void authoritiesOfUser_ignoresUndeclaredRole() {
        User user = User.builder()
                .mainRole(MainRoleEnum.USER)
                .appSpecificRoles(Set.of(role("REMOVED_ROLE")))
                .build();

        assertEquals(Set.of("ROLE_USER", "item:read"), names(roleService.authoritiesOf(user)));
    }

    /** GET /roles lists the main roles with the local permissions granted to them. */
    @Test
    void getRoles_main_listsLocalPermissionsOfMainRoles() {
        List<RoleDto> roles = roleService.getRoles(RoleScope.MAIN);

        assertEquals(List.of("ADMIN", "MANAGER", "USER"),
                roles.stream().map(RoleDto::name).sorted().toList());
        RoleDto manager = roles.stream().filter(r -> r.name().equals("MANAGER")).findFirst().orElseThrow();
        assertEquals(List.of("item:delete-self", "item:read", "item:update-self", "item:write"), manager.permissions());
    }

    /** GET /roles lists the persisted local roles with their declared permissions. */
    @Test
    void getRoles_local_listsPersistedRolesWithDeclaredPermissions() {
        when(roleRepository.findAll()).thenReturn(List.of(role(TestLocalRoleEnum.LOCAL_MANAGER.name())));

        List<RoleDto> roles = roleService.getRoles(RoleScope.LOCAL);

        assertEquals(1, roles.size());
        assertEquals("LOCAL", roles.get(0).type());
        assertEquals(List.of("item:delete-self", "item:read", "item:update-self", "item:write"), roles.get(0).permissions());
    }
}
