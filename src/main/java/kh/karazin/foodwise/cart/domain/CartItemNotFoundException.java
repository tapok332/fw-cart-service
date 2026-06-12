package kh.karazin.foodwise.cart.domain;

/**
 * Raised by {@link Cart} when an operation targets an item that is not
 * present in the cart. Translated to the service-level error contract
 * (HTTP 404) by the application layer.
 */
public class CartItemNotFoundException extends RuntimeException {

    public CartItemNotFoundException(ItemId itemId) {
        super("Item not found in cart: " + itemId.value());
    }
}
