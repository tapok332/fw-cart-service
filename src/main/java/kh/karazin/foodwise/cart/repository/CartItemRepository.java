package kh.karazin.foodwise.cart.repository;

import kh.karazin.foodwise.cart.entity.CartItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for cart item operations.
 */
public interface CartItemRepository extends JpaRepository<CartItemEntity, UUID> {

    List<CartItemEntity> findByItemId(String itemId);
}
