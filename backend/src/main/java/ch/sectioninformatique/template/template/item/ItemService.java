package ch.sectioninformatique.template.template.item;

import jakarta.persistence.EntityManager;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import ch.sectioninformatique.template.template.common.DeletionFilter;
import ch.sectioninformatique.template.template.item.ItemExceptions.ItemNotFoundException;
import ch.sectioninformatique.template.template.item.ItemExceptions.UnauthorizedItemException;
import ch.sectioninformatique.template.template.security.AuthenticatedUser;
import ch.sectioninformatique.template.template.security.Permission;
import ch.sectioninformatique.template.template.security.PermissionEnum;
import ch.sectioninformatique.template.template.user.User;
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

    /**
     * The operations on an existing item, with the permissions allowing them on
     * one's own items ({@code self}) or on every item ({@code all}). Restoring
     * undoes a deletion, so it needs the delete permissions.
     */
    private enum Operation {
        UPDATE(PermissionEnum.ITEM_UPDATE_SELF, PermissionEnum.ITEM_UPDATE_ALL),
        DELETE(PermissionEnum.ITEM_DELETE_SELF, PermissionEnum.ITEM_DELETE_ALL),
        RESTORE(PermissionEnum.ITEM_DELETE_SELF, PermissionEnum.ITEM_DELETE_ALL);

        private final Permission self;
        private final Permission all;

        Operation(Permission self, Permission all) {
            this.self = self;
            this.all = all;
        }
    }

    @Autowired
    private ItemRepository itemRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private EntityManager entityManager;
    @Autowired
    private AuthenticatedUser authenticatedUser;

    /**
     * Constructs a new ItemService with the required repositories.
     *
     * @param itemRepository    Repository for item operations
     * @param userRepository    Repository for user operations
     * @param entityManager     The JPA entity manager
     * @param authenticatedUser The user of the authenticated request
     */
    public ItemService(ItemRepository itemRepository, UserRepository userRepository, EntityManager entityManager,
            AuthenticatedUser authenticatedUser) {
        this.itemRepository = itemRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
        this.authenticatedUser = authenticatedUser;
    }



    /**
     * Restore a soft-deleted item by its ID.
     * Needs item:delete-self for one's own items, item:delete-all for any item.
     * @param id The unique identifier of the item to restore
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to restore the item
     * @return the restored item
     */
    public Item restoreItem(Long id) {
        Item item = findModifiableItem(id, Operation.RESTORE);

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
        return userRepository.findById(authenticatedUser.id())
            .orElseThrow(UserNotFoundException::new);
    }

    /**
     * Checks whether the authenticated user is the author of an item. An item
     * whose author was permanently deleted (author set to null) has no author
     * anymore.
     *
     * @param item The item
     * @return true if the authenticated user is the item's author
     */
    private boolean isAuthor(Item item) {
        return item.getAuthor() != null && item.getAuthor().getId() == authenticatedUser.id();
    }

    /**
     * Finds an item the authenticated user may modify: any item with the
     * operation's {@code -all} permission, only their own items with its
     * {@code -self} permission. Soft-deleted items are found too.
     *
     * @param id        The id of the item
     * @param operation The attempted operation
     * @return The item
     * @throws ItemNotFoundException if no item has this id
     * @throws UnauthorizedItemException if the user may not do this operation
     *                                   on this item
     */
    private Item findModifiableItem(Long id, Operation operation) {
        Item item = itemRepository.findById(id)
            .orElseThrow(() -> new ItemNotFoundException(id));

        if (!authenticatedUser.canActOn(isAuthor(item), operation.self, operation.all)) {
            logger.debug("Authorization failed - User may not {} item {}", operation, id);
            throw new UnauthorizedItemException(operation.name().toLowerCase());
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
     * Needs item:delete-self for one's own items, item:delete-all for any item.
     *
     * @param id The unique identifier of the item to delete
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to delete the item
     */
    public void deleteItem(final Long id) {
        findModifiableItem(id, Operation.DELETE);

        itemRepository.deleteById(id);
    }

    /**
     * Permanently deletes an item from the system.
     * Needs item:delete-self for one's own items, item:delete-all for any item.
     *
     * @param id The unique identifier of the item to delete
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to delete the item
     */
    public void deletePermanentById(Long id) {
        findModifiableItem(id, Operation.DELETE);

        itemRepository.deletePermanentlyById(id);
    }

    /**
     * Updates an existing item in the system.
     * Needs item:update-self for one's own items, item:update-all for any item.
     *
     * @param id The unique identifier of the item to update
     * @param newItem The new item data to apply
     * @return The updated item
     * @throws ItemNotFoundException if the item is not found
     * @throws UnauthorizedItemException if the current user is not authorized to update the item
     */
    public Item updateItem(Long id, Item newItem) {
        Item item = findModifiableItem(id, Operation.UPDATE);

        // Only the content changes: the author stays the item's creator,
        // even when someone else's item is updated with item:update-all
        item.setName(newItem.getName());
        item.setDescription(newItem.getDescription());
        logger.debug("Item updated successfully - ID: {}, New name: {}", id, newItem.getName());
        return itemRepository.save(item);
    }
}
