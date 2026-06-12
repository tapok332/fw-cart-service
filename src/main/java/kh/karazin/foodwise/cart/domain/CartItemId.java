package kh.karazin.foodwise.cart.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of a single {@link CartItem} line within a cart.
 *
 * <p>Distinct from {@link ItemId}: this is the persistence identity of the
 * cart line itself, while {@link ItemId} references the catalog listing the
 * line points at.
 */
public record CartItemId(UUID value) {

    public CartItemId {
        Objects.requireNonNull(value, "value");
    }
}
