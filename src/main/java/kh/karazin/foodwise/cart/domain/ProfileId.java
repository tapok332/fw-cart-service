package kh.karazin.foodwise.cart.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of the user profile that owns a cart.
 */
public record ProfileId(UUID value) {

    public ProfileId {
        Objects.requireNonNull(value, "value");
    }
}
