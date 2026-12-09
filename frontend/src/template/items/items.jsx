import React, { useMemo, useCallback, useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';

import { getItems, modifyItem, deleteItem, restoreItem, hardDeleteItem } from './api/api';
import ItemForm from './itemForm';
import ItemDetail from './itemDetail';
import { apiErrorMessage, logApiError } from '../auth/apiError';
import { Button, PopUp, List } from '@orif-informatique/react-components-library';
import useAuthStore from '../auth/authStore';

const Items = () => {
    const { t } = useTranslation('items');
    const hasPermission = useAuthStore((state) => state.hasPermission);
    // Updating, deleting and restoring need the "-self" permission (own items
    // only) or the "-all" one (every item). The list shows an action for every
    // row: on another user's item, a "-self" permission gets a 403 from the
    // backend, shown as an error. Restoring undoes a deletion: delete permissions.
    const canUpdate = useAuthStore((state) => state.hasPermission("item:update-self") || state.hasPermission("item:update-all"));
    const canDelete = useAuthStore((state) => state.hasPermission("item:delete-self") || state.hasPermission("item:delete-all"));
    const [items, setItems] = useState([]);
    const [isLoading, setIsLoading] = useState(false);
    const [error, setError] = useState(null);
    const [showDeleted, setShowDeleted] = useState(false);
    const [formOpen, setFormOpen] = useState(false);
    const [selectedItem, setSelectedItem] = useState(null);
    const [itemOpen, setItemOpen] = useState(false);

    const showRequestError = useCallback((err, fallback) => {
        const isUnauthenticated = err?.response?.status === 401 && !useAuthStore.getState().user;
        if (!isUnauthenticated) setError(apiErrorMessage(err, fallback));
    }, []);

    // Fetch items on mount and when showDeleted changes.
    // Cleanup ignores stale responses to prevent race conditions.
    useEffect(() => {
        let ignore = false;
        setIsLoading(true);
        setError(null);
        getItems(showDeleted ? 'ALL' : 'ACTIVE')
            .then((data) => {
                if (!ignore) setItems(data);
            })
            .catch((err) => {
                if (!ignore) showRequestError(err, t("fetch_error", "Failed to load items."));
            })
            .finally(() => {
                if (!ignore) setIsLoading(false);
            });
        return () => { ignore = true; };
    }, [showDeleted, showRequestError, t]);

    // Imperative refresh for event handlers (after mutations).
    const fetchItems = useCallback(async () => {
        setIsLoading(true);
        setError(null);
        try {
            const data = await getItems(showDeleted ? 'ALL' : 'ACTIVE');
            setItems(data);
        } catch (err) {
            showRequestError(err, t("fetch_error", "Failed to load items."));
        } finally {
            setIsLoading(false);
        }
    }, [showDeleted, showRequestError, t]);

    useEffect(() => {
        fetchItems();
    }, [fetchItems]);

    // Runs a list action, then reloads the list; shows the error if it fails
    // (e.g. 403 when the user is not the author of the item)
    const runAction = useCallback(async (action) => {
        try {
            await action();
            await fetchItems();
        } catch (err) {
            logApiError("Item action failed:", err);
            showRequestError(err, t("action_error", "The action failed."));
        }
    }, [fetchItems, showRequestError, t]);

    // The list shows items formatted for display (dates, author name): the
    // detail view and the form get the original item
    const originalItem = useCallback((row) => items.find((item) => item.id === row.id) ?? row, [items]);

    const actions = useMemo(() => ({
        // Clicking a row opens its detail
        view: { permission: "item:read", onClick: (row) => { setSelectedItem(originalItem(row)); setItemOpen(true); } },
        // An action left out is not shown
        ...(canUpdate && {
            edit: { onClick: (row) => { setSelectedItem(originalItem(row)); setFormOpen(true); } },
        }),
        ...(canDelete && {
            delete: { onClick: (item) => runAction(() => deleteItem(item.id)) },
            restore: { onClick: (item) => runAction(() => restoreItem(item.id)) },
            hardDelete: { onClick: (item) => runAction(() => hardDeleteItem(item.id)) },
        }),
        viewDeleted: { permission: "item:read" },
    }), [runAction, originalItem, canUpdate, canDelete]);

    return (
        <div>
            {formOpen ? (
                <PopUp
                    onClose={() => setFormOpen(false)}
                    title={selectedItem ? t("edit_item", "Edit Item") : t("create_item", "Create Item")}
                    children={<ItemForm item={selectedItem} onClose={() => { setFormOpen(false); fetchItems(); }} />}
                />
            ) : null}
            {itemOpen ? (
                <PopUp
                    onClose={() => setItemOpen(false)}
                    title={t("item_details", "Item Details")}
                    children={<ItemDetail item={selectedItem} onClose={() => { setItemOpen(false); }} />}
                />
            ) : null
                    }

            {isLoading && <p className="text-center text-gray-500 py-4">{t("loading", "Loading...")}</p>}
            {error && <p className="text-center text-red-500 py-4">{error}</p>}
            {hasPermission("item:write") && <Button label={t("create_item", "Create Item")} variant="primary" className="mb-4" onClick={() => { setSelectedItem(null); setFormOpen(true); }} />}
            <List
                items={items.map((item) => ({
                    ...item,
                    author: item.author ? `${item.author.firstName ?? ''} ${item.author.lastName ?? ''}`.trim() : t("unknown_author", "Unknown author"),
                    createdAt: new Date(item.createdAt).toLocaleString(),
                    updatedAt: new Date(item.updatedAt).toLocaleString(),
                }))}
                columns={["id", "name", "author", "description", "createdAt", "updatedAt"]}
                columnsLabels={{
                    id: "#",
                    name: t("name", "Name"),
                    author: t("author", "Author"),
                    description: t("description", "Description"),
                    createdAt: t("createdAt", "Created At"),
                    updatedAt: t("updatedAt", "Updated At"),
                }}
                actions={actions}
                hasPermission={hasPermission}
                actionsLabel={t("actions", "Actions")}
                showDeletedLabel={t("show_deleted", "Show deleted items")}
                noItemsLabel={t("no_items", "No items to display.")}
                showDeleted={showDeleted}
                onToggleShowDeleted={setShowDeleted}
                isDeletedKey = 'deleted'
                confirmHardDeleteTitle={t("confirm_hard_delete", "Confirm Permanent Deletion")}
                confirmHardDeleteText={t("confirm_hard_delete_text", "Are you sure you want to permanently delete this item? This action cannot be undone.")}
            />
        </div>
    );
};

export default Items;
