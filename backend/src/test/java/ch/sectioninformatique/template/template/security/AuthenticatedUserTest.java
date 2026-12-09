package ch.sectioninformatique.template.template.security;

import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_ALL;
import static ch.sectioninformatique.template.template.security.PermissionEnum.ITEM_UPDATE_SELF;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import ch.sectioninformatique.template.template.user.UserDto;

class AuthenticatedUserTest {

    private final AuthenticatedUser authenticatedUser = new AuthenticatedUser();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    /** Authenticates a user with the given id and permissions. */
    private void authenticate(long id, Permission... permissions) {
        UserDto principal = UserDto.builder().id(id).login("user@test.com").build();
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, "token",
                Arrays.stream(permissions).map(p -> new SimpleGrantedAuthority(p.getPermission())).toList()));
    }

    @Test
    void id_returnsPrincipalId() {
        authenticate(42L);

        assertEquals(42L, authenticatedUser.id());
    }

    @Test
    void id_withoutAuthentication_throws() {
        assertThrows(IllegalStateException.class, authenticatedUser::id);
    }

    @Test
    void hasPermission_withoutAuthentication_isFalse() {
        assertFalse(authenticatedUser.hasPermission(ITEM_UPDATE_SELF));
    }

    /** The -self permission allows acting on one's own resources only. */
    @Test
    void canActOn_withSelfPermission_onlyOwnResources() {
        authenticate(1L, ITEM_UPDATE_SELF);

        assertTrue(authenticatedUser.canActOn(true, ITEM_UPDATE_SELF, ITEM_UPDATE_ALL));
        assertFalse(authenticatedUser.canActOn(false, ITEM_UPDATE_SELF, ITEM_UPDATE_ALL));
    }

    /** The -all permission allows acting on every resource, one's own included. */
    @Test
    void canActOn_withAllPermission_everyResource() {
        authenticate(1L, ITEM_UPDATE_ALL);

        assertTrue(authenticatedUser.canActOn(true, ITEM_UPDATE_SELF, ITEM_UPDATE_ALL));
        assertTrue(authenticatedUser.canActOn(false, ITEM_UPDATE_SELF, ITEM_UPDATE_ALL));
    }

    /** Without either permission, not even the owner may act. */
    @Test
    void canActOn_withoutPermission_nothing() {
        authenticate(1L);

        assertFalse(authenticatedUser.canActOn(true, ITEM_UPDATE_SELF, ITEM_UPDATE_ALL));
    }
}
