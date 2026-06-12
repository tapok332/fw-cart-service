package kh.karazin.foodwise.cart.repository;

import kh.karazin.foodwise.cart.entity.CartEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository for cart operations.
 */
public interface CartRepository extends JpaRepository<CartEntity, UUID> {

    Optional<CartEntity> findByProfileId(UUID profileId);
}
