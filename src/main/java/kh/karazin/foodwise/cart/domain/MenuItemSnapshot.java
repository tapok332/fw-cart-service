package kh.karazin.foodwise.cart.domain;

import kh.karazin.foodwise.common.money.Money;

import java.util.Objects;

/**
 * Authoritative, server-resolved view of a catalog listing at the moment an
 * item is added to a cart. The snapshot is the only way data enters
 * {@link Cart#addItem}: name, price and store ownership always come from
 * store-service, never from the client request (ADR 0002, ADR 0005).
 *
 * <p>{@code imageUrl} is optional; every other component is mandatory —
 * an incomplete catalog payload must be rejected at the gateway adapter
 * before a snapshot is ever constructed.
 */
public record MenuItemSnapshot(
        ItemId itemId,
        String name,
        Money price,
        StoreId storeId,
        String imageUrl
) {

    public MenuItemSnapshot {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(price, "price");
        Objects.requireNonNull(storeId, "storeId");
    }
}
