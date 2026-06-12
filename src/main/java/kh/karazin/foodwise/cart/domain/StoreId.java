package kh.karazin.foodwise.cart.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifier of the store a cart line belongs to. Always resolved
 * server-side from store-service, never taken from the client
 * (ADR 0002 — cart cross-store prevention).
 */
public record StoreId(UUID value) {

    public StoreId {
        Objects.requireNonNull(value, "value");
    }
}
