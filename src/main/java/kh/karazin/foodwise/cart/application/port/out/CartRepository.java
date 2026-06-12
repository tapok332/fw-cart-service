package kh.karazin.foodwise.cart.application.port.out;

import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;

import java.util.List;
import java.util.Optional;

/**
 * Outbound port for cart persistence.
 */
public interface CartRepository {

    Optional<Cart> findByProfileId(ProfileId profileId);

    /** Carts that contain at least one line referencing the given listing. */
    List<Cart> findAllContainingItem(ItemId itemId);

    /**
     * Persists the aggregate state and returns it with persistence-assigned
     * identifiers ({@link Cart#id()}, line ids) populated.
     */
    Cart save(Cart cart);
}
