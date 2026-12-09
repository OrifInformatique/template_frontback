package ch.sectioninformatique.template.template.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import ch.sectioninformatique.template.template.user.UserDto;

/**
 * Access to the user of the authenticated request, for the authorization checks
 * a service makes on a given resource (which {@code @PreAuthorize} can't do).
 *
 * <p>Ownership-based permissions come in pairs: a {@code -self} permission
 * allows an action on the user's own resources, an {@code -all} permission
 * allows it on every resource (e.g. {@code item:update-self} and
 * {@code item:update-all}). The controller requires either one, the service
 * checks the resource with {@link #canActOn(boolean, Permission, Permission)}.
 *
 * <p>Also usable in security expressions, as
 * {@code @PreAuthorize("@authenticatedUser...")}.
 */
@Component("authenticatedUser")
public class AuthenticatedUser {

    /**
     * Checks whether the authenticated user has a permission, whether it was
     * granted locally or by spring-auth.
     *
     * @param permission the permission
     * @return true if the authenticated user has it, false if not or if the
     *         request is not authenticated
     */
    public boolean hasPermission(Permission permission) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> permission.getPermission().equals(authority.getAuthority()));
    }

    /**
     * Returns the id of the authenticated user: the spring-auth id, which is
     * also the local user id.
     *
     * @return the id of the authenticated user
     * @throws IllegalStateException if the request is not authenticated by a token
     */
    public long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserDto principal)) {
            throw new IllegalStateException("No authenticated user in the security context");
        }
        return principal.getId();
    }

    /**
     * Checks whether the authenticated user may act on a resource: with the
     * {@code all} permission on any resource, with the {@code self} permission
     * only on their own.
     *
     * @param isOwner whether the authenticated user owns the resource
     * @param self    the permission to act on one's own resources
     * @param all     the permission to act on every resource
     * @return true if the authenticated user may act on the resource
     */
    public boolean canActOn(boolean isOwner, Permission self, Permission all) {
        return hasPermission(all) || (isOwner && hasPermission(self));
    }
}
