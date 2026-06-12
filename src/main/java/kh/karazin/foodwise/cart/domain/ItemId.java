package kh.karazin.foodwise.cart.domain;

import java.util.Objects;

/**
 * Reference to a catalog listing that a cart line points at — a store-service
 * menu item or a surprise box. Kept as an opaque string because both id
 * families arrive as strings on the wire ({@code itemId} field).
 */
public record ItemId(String value) {

    public ItemId {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("ItemId must not be blank");
        }
    }
}
