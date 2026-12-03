package ch.sectioninformatique.template.template.item;

import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import ch.sectioninformatique.template.template.common.DeletionFilter;
import ch.sectioninformatique.template.template.item.ItemExceptions.ItemNotFoundException;
import ch.sectioninformatique.template.template.item.ItemExceptions.UnauthorizedItemException;
import ch.sectioninformatique.template.template.user.User;
import ch.sectioninformatique.template.template.user.UserDto;
import ch.sectioninformatique.template.template.user.UserExceptions.UserNotFoundException;
import ch.sectioninformatique.template.template.user.UserRepository;

/**
 * Service class for managing items in the system.
 * This class handles all business logic related to items, including CRUD operations
 * and authorization checks. It acts as a bridge between the repository layer and
 * the controller layer.
 */
@Service
public class ItemService {

    private static final Logger logger = LoggerFactory.getLogger(ItemService.class);

    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;

    /**
     * Constructs a new ItemService with the required repositories.
     *
     * @param itemRepository Repository for item operations
     * @param userRepository Repository for user operations
     */
    public ItemService(ItemRepository itemRepository, UserRepository userRepository, EntityManager entityManager) {
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
    }



    /**
     * Restore a soft-deleted item by its ID.
     * Only the item's author or users with admin privileges can restore an item.
     * @param id The unique identifier of the item to restore
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to restore the item
     * @return the restored item
     */
    public Item restoreItem(Long id) {
        Item item = findModifiableItem(id, "restore");

        item.setDeleted(false);
        return itemRepository.save(item);
    }

    /**
     * Retrieves the local user matching the authenticated user.
     * The principal is the user read from the JWT: its id is the spring-auth id,
     * also the local user id. The local user always exists here, as
     * UserAuthenticationProvider gets or creates it when validating the token.
     *
     * @return The current local user
     * @throws UserNotFoundException if no local user has the authenticated id
     */
    private User getCurrentUser() {
        UserDto principal = (UserDto) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return userRepository.findById(principal.getId())
            .orElseThrow(UserNotFoundException::new);
    }

    /**
     * Checks whether a user is the author of an item. An item whose author was
     * permanently deleted (author set to null) has no author anymore.
     *
     * @param item The item
     * @param user The user
     * @return true if the user is the item's author
     */
    private boolean isAuthor(Item item, User user) {
        return item.getAuthor() != null && item.getAuthor().getId() == user.getId();
    }

    /**
     * Checks whether the authenticated user is an administrator, who may modify
     * any item.
     *
     * @return true if the user has the ROLE_ADMIN or ROLE_SUPER_ADMIN authority
     */
    private boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"))
            || authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_SUPER_ADMIN"));
    }

    /**
     * Finds an item the authenticated user may modify (update, delete, restore):
     * an administrator may modify any item, other users only their own items.
     * Soft-deleted items are found too.
     *
     * @param id        The id of the item
     * @param operation The attempted operation, for the error
     * @return The item
     * @throws ItemNotFoundException if no item has this id
     * @throws UnauthorizedItemException if the user is neither an administrator
     *                                   nor the author of the item
     */
    private Item findModifiableItem(Long id, String operation) {
        Item item = itemRepository.findById(id)
            .orElseThrow(() -> new ItemNotFoundException(id));

        if (!isAdmin() && !isAuthor(item, getCurrentUser())) {
            logger.debug("Authorization failed - User is not the author of item {}", id);
            throw new UnauthorizedItemException(operation);
        }
        return item;
    }

    /**
     * Creates a new item in the system.
     * The item is associated with the current user as its author.
     *
     * @param newItem The item to create
     * @return The created item with its author set
     */
    public Item createItem(Item newItem) {
        User author = getCurrentUser();

        newItem.setAuthor(author);
        
        return itemRepository.save(newItem);
    }

    /**
     * Retrieves an item by its unique identifier.
     *
     * @param id The unique identifier of the item
     * @return An Optional containing the item if found, empty otherwise
     */
    public Optional<Item> getItem(final Long id) {
        return itemRepository.findById(id);
    }

    /**
     * Retrieves items in the system, filtered by their soft-delete state.
     *
     * @param filter which subset of items to return: {@link DeletionFilter#ACTIVE},
     *               {@link DeletionFilter#DELETED} or {@link DeletionFilter#ALL}
     * @return the matching list of items
     */
    public List<Item> getItems(DeletionFilter filter) {
        return switch (filter) {
            case ACTIVE -> itemRepository.findAllByDeletedFalse();
            case DELETED -> itemRepository.findAllByDeletedTrue();
            case ALL -> itemRepository.findAllIncludingDeleted();
        };
    }

    /**
     * Deletes an item from the system.
     * Only the item's author or users with admin privileges can delete an item.
     *
     * @param id The unique identifier of the item to delete
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to delete the item
     */
    public void deleteItem(final Long id) {
        findModifiableItem(id, "delete");

        itemRepository.deleteById(id);
    }

    /**
     * Permanently deletes an item from the system.
     * Only the item's author or users with admin privileges can delete an item.
     *
     * @param id The unique identifier of the item to delete
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to delete the item
     */
    public void deletePermanentById(Long id) {
        findModifiableItem(id, "delete");

        itemRepository.deletePermanentlyById(id);
    }

    /**
     * Updates an existing item in the system.
     * Only the item's author or users with admin privileges can update an item.
     *
     * @param id The unique identifier of the item to update
     * @param newItem The new item data to apply
     * @return The updated item
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to update the item
     */
    public Item updateItem(Long id, Item newItem) {
        Item item = findModifiableItem(id, "update");

        // Only the content changes: the author stays the item's creator,
        // even when an admin updates someone else's item
        item.setName(newItem.getName());
        item.setDescription(newItem.getDescription());
        logger.debug("Item updated successfully - ID: {}, New name: {}", id, newItem.getName());
        return itemRepository.save(item);
    }
}
