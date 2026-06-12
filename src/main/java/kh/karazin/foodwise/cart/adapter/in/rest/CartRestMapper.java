package kh.karazin.foodwise.cart.adapter.in.rest;

import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.CartItem;

/**
 * Maps the {@link Cart} domain aggregate to the REST wire shape.
 * Explicit mapping — the wire contract is pinned independently of the
 * domain model.
 */
final class CartRestMapper {

    private CartRestMapper() {
    }

    static CartDto toDto(Cart cart) {
        var items = cart.items().stream()
                .map(CartRestMapper::toDto)
                .toList();
        return new CartDto(cart.id().value(), items, cart.totalPrice(), cart.itemCount());
    }

    private static CartItemDto toDto(CartItem item) {
        return new CartItemDto(
                item.id() != null ? item.id().value() : null,
                item.itemId().value(),
                item.name(),
                item.price(),
                item.quantity(),
                item.storeId().value(),
                item.imageUrl()
        );
    }
}
