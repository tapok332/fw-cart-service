package kh.karazin.foodwise.cart.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of a {@link Cart} aggregate.
 */
public record CartId(UUID value) {

    public CartId {
        Objects.requireNonNull(value, "value");
    }
}
