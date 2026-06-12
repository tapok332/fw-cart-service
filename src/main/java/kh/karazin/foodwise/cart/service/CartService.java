package kh.karazin.foodwise.cart.service;

import kh.karazin.foodwise.cart.dto.AddToCartRequest;
import kh.karazin.foodwise.cart.dto.CartDto;
import kh.karazin.foodwise.cart.dto.CartItemDto;
import kh.karazin.foodwise.cart.entity.CartEntity;
import kh.karazin.foodwise.cart.entity.CartItemEntity;
import kh.karazin.foodwise.cart.repository.CartItemRepository;
import kh.karazin.foodwise.cart.repository.CartRepository;
import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.money.Money;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Currency;
import java.util.UUID;

/**
 * Service handling cart operations.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final StoreServiceClient storeServiceClient;

    /**
     * Retrieves the cart for the given user, creating one if it does not exist.
     */
    @Transactional(readOnly = true)
    public CartDto getCart(UUID userId) {
        CartEntity cart = getOrCreateCart(userId);
        return toCartDto(cart);
    }

    /**
     * Adds an item to the user's cart after validating it with store-service.
     */
    @Transactional
    public CartDto addToCart(AddToCartRequest request, UUID userId) {
        InternalMenuItemDto menuItem = storeServiceClient.getMenuItem(request.itemId());

        // storeId is the cross-store integrity anchor: it MUST come from store-service,
        // never from the client request, otherwise an attacker could attach an item to
        // a foreign store and break order-service's store-scoped validation downstream
        // (Pack 1, task 1.5 — see docs/decisions/0002-cart-cross-store-prevention.md).
        if (menuItem.name() == null || menuItem.price() == null || menuItem.storeId() == null) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.SERVICE_UNAVAILABLE,
                    "Incomplete menu item payload from store-service: " + request.itemId());
        }

        String name = menuItem.name();
        Money price = menuItem.price();
        UUID storeId = menuItem.storeId();
        String imageUrl = menuItem.imageUrl();

        CartEntity cart = getOrCreateCart(userId);

        // Check if item already exists in cart — if so, increment quantity
        var existingItem = cart.getItems().stream()
                .filter(item -> item.getItemId().equals(request.itemId()))
                .findFirst();

        if (existingItem.isPresent()) {
            existingItem.get().setQuantity(existingItem.get().getQuantity() + request.quantity());
        } else {
            CartItemEntity cartItem = CartItemEntity.builder()
                    .cart(cart)
                    .itemId(request.itemId())
                    .name(name)
                    .price(price)
                    .quantity(request.quantity())
                    .storeId(storeId)
                    .imageUrl(imageUrl)
                    .build();
            cart.getItems().add(cartItem);
        }

        cart.setTotalPrice(cart.getTotalPrice());
        cartRepository.save(cart);

        return toCartDto(cart);
    }

    /**
     * Removes an item from the user's cart by item ID.
     */
    @Transactional
    public CartDto removeFromCart(String itemId, UUID userId) {
        CartEntity cart = cartRepository.findByProfileId(userId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Cart not found"));

        cart.getItems().removeIf(item -> item.getItemId().equals(itemId));
        cart.setTotalPrice(cart.getTotalPrice());
        cartRepository.save(cart);

        return toCartDto(cart);
    }

    /**
     * Updates the quantity of a specific item in the user's cart.
     */
    @Transactional
    public CartDto updateQuantity(String itemId, int quantity, UUID userId) {
        if (quantity < 1) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.INVALID_REQUEST, "Quantity must be at least 1");
        }

        CartEntity cart = cartRepository.findByProfileId(userId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Cart not found"));

        CartItemEntity item = cart.getItems().stream()
                .filter(i -> i.getItemId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Item not found in cart"));

        item.setQuantity(quantity);
        cart.setTotalPrice(cart.getTotalPrice());
        cartRepository.save(cart);

        return toCartDto(cart);
    }

    /**
     * Clears all items from the user's cart.
     */
    @Transactional
    public void clearCart(UUID userId) {
        CartEntity cart = cartRepository.findByProfileId(userId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Cart not found"));

        cart.getItems().clear();
        cart.setTotalPrice(Money.ofMinor(0L, Currency.getInstance("UAH")));
        cartRepository.save(cart);
    }

    /**
     * Clears the user's cart if one exists; no-op otherwise. Used by the
     * order.created consumer, where a missing cart is a normal state (e.g.
     * guest-buffered checkout) and must not surface as an error.
     */
    @Transactional
    public void clearCartIfPresent(UUID userId) {
        cartRepository.findByProfileId(userId).ifPresent(cart -> {
            cart.getItems().clear();
            cart.setTotalPrice(Money.ofMinor(0L, Currency.getInstance("UAH")));
            cartRepository.save(cart);
        });
    }

    private CartEntity getOrCreateCart(UUID userId) {
        return cartRepository.findByProfileId(userId)
                .orElseGet(() -> {
                    CartEntity newCart = CartEntity.builder()
                            .profileId(userId)
                            .build();
                    return cartRepository.save(newCart);
                });
    }

    private CartDto toCartDto(CartEntity cart) {
        var items = cart.getItems().stream()
                .map(item -> new CartItemDto(
                        item.getId(),
                        item.getItemId(),
                        item.getName(),
                        item.getPrice(),
                        item.getQuantity(),
                        item.getStoreId(),
                        item.getImageUrl()
                ))
                .toList();
        return new CartDto(cart.getId(), items, cart.getTotalPrice(), cart.getItemCount());
    }
}
