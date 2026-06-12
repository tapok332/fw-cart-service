package kh.karazin.foodwise.cart.application.port.in;

import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;

/**
 * Inbound port for user-driven cart operations (REST adapter).
 */
public interface ManageCartUseCase {

    /** Returns the user's cart, creating an empty one if none exists. */
    Cart getCart(ProfileId profileId);

    /**
     * Adds a catalog listing to the user's cart. Name, price and store
     * ownership are resolved server-side from store-service; the client
     * supplies only the listing reference and quantity.
     */
    Cart addToCart(ProfileId profileId, ItemId itemId, int quantity);

    /** Sets the quantity of an existing cart line. */
    Cart updateQuantity(ProfileId profileId, ItemId itemId, int quantity);

    /** Removes a listing from the user's cart. */
    Cart removeFromCart(ProfileId profileId, ItemId itemId);

    /** Removes all lines from the user's cart. */
    void clearCart(ProfileId profileId);
}
