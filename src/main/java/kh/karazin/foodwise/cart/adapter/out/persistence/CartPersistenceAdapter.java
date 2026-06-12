package kh.karazin.foodwise.cart.adapter.out.persistence;

import kh.karazin.foodwise.cart.application.port.out.CartRepository;
import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.CartId;
import kh.karazin.foodwise.cart.domain.CartItem;
import kh.karazin.foodwise.cart.domain.CartItemId;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.cart.domain.StoreId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Persistence adapter implementing the {@link CartRepository} outbound port.
 * Maps between the domain aggregate and the JPA model explicitly; the domain
 * never sees JPA types.
 */
@Component
@RequiredArgsConstructor
class CartPersistenceAdapter implements CartRepository {

    private final CartJpaRepository cartJpaRepository;

    @Override
    public Optional<Cart> findByProfileId(ProfileId profileId) {
        return cartJpaRepository.findByProfileId(profileId.value())
                .map(CartPersistenceAdapter::toDomain);
    }

    @Override
    public List<Cart> findAllContainingItem(ItemId itemId) {
        return cartJpaRepository.findAllContainingItem(itemId.value()).stream()
                .map(CartPersistenceAdapter::toDomain)
                .toList();
    }

    @Override
    public Cart save(Cart cart) {
        CartEntity entity = cart.id() == null
                ? newEntity(cart)
                : reconcile(cart);
        entity.setTotalPrice(cart.totalPrice());
        return toDomain(cartJpaRepository.save(entity));
    }

    private CartEntity newEntity(Cart cart) {
        CartEntity entity = CartEntity.builder()
                .profileId(cart.profileId().value())
                .build();
        cart.items().forEach(item -> entity.getItems().add(newItemEntity(entity, item)));
        return entity;
    }

    /**
     * Writes the aggregate state onto the managed entity loaded in the
     * current transaction: removed lines are orphan-deleted, surviving lines
     * are updated in place (preserving {@code created_at}), and new lines —
     * recognizable by their null id — are appended.
     */
    private CartEntity reconcile(Cart cart) {
        CartEntity entity = cartJpaRepository.findById(cart.id().value())
                .orElseThrow(() -> new IllegalStateException(
                        "Cart disappeared during transaction: " + cart.id().value()));

        Map<UUID, CartItem> domainItemsById = new HashMap<>();
        for (CartItem item : cart.items()) {
            if (item.id() != null) {
                domainItemsById.put(item.id().value(), item);
            }
        }

        entity.getItems().removeIf(itemEntity -> !domainItemsById.containsKey(itemEntity.getId()));
        for (CartItemEntity itemEntity : entity.getItems()) {
            CartItem domainItem = domainItemsById.get(itemEntity.getId());
            itemEntity.setName(domainItem.name());
            itemEntity.setPrice(domainItem.price());
            itemEntity.setQuantity(domainItem.quantity());
            itemEntity.setImageUrl(domainItem.imageUrl());
        }
        cart.items().stream()
                .filter(item -> item.id() == null)
                .forEach(item -> entity.getItems().add(newItemEntity(entity, item)));

        return entity;
    }

    private static CartItemEntity newItemEntity(CartEntity cart, CartItem item) {
        return CartItemEntity.builder()
                .cart(cart)
                .itemId(item.itemId().value())
                .name(item.name())
                .price(item.price())
                .quantity(item.quantity())
                .storeId(item.storeId().value())
                .imageUrl(item.imageUrl())
                .build();
    }

    private static Cart toDomain(CartEntity entity) {
        List<CartItem> items = entity.getItems().stream()
                .map(CartPersistenceAdapter::toDomain)
                .toList();
        return Cart.restore(
                new CartId(entity.getId()),
                new ProfileId(entity.getProfileId()),
                items);
    }

    private static CartItem toDomain(CartItemEntity entity) {
        return CartItem.restore(
                new CartItemId(entity.getId()),
                new ItemId(entity.getItemId()),
                entity.getName(),
                entity.getPrice(),
                entity.getQuantity(),
                new StoreId(entity.getStoreId()),
                entity.getImageUrl());
    }
}
