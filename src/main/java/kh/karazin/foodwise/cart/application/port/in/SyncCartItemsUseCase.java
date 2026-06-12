package kh.karazin.foodwise.cart.application.port.in;

import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.common.money.Money;

/**
 * Inbound port for event-driven cart maintenance (Kafka adapter):
 * keeping cart lines consistent with catalog and order lifecycle events.
 */
public interface SyncCartItemsUseCase {

    /**
     * Propagates a catalog update (name, price, image) to every cart line
     * referencing the listing.
     *
     * @return total number of cart lines updated across all carts
     */
    int applyMenuItemUpdate(ItemId itemId, String name, Money price, String imageUrl);

    /**
     * Removes the listing from every cart that contains it (e.g. a surprise
     * box that went out of stock).
     *
     * @return total number of cart lines removed across all carts
     */
    int removeItemFromAllCarts(ItemId itemId);

    /**
     * Clears the user's cart if one exists; no-op otherwise. Used by the
     * order.created consumer, where a missing cart is a normal state (e.g.
     * guest-buffered checkout) and must not surface as an error.
     */
    void clearCartIfPresent(ProfileId profileId);
}
