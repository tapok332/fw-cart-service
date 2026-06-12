package kh.karazin.foodwise.cart.application.usecase;

import kh.karazin.foodwise.cart.application.port.in.ManageCartUseCase;
import kh.karazin.foodwise.cart.application.port.in.SyncCartItemsUseCase;
import kh.karazin.foodwise.cart.application.port.out.CartRepository;
import kh.karazin.foodwise.cart.application.port.out.StoreCatalogGateway;
import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.CartItemNotFoundException;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.money.Money;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application service orchestrating cart use cases. The domain aggregate
 * decides; this layer loads/saves it through the outbound ports and
 * translates domain failures into the service-level error contract.
 */
@Slf4j
@Service
@RequiredArgsConstructor
class CartService implements ManageCartUseCase, SyncCartItemsUseCase {

    private final CartRepository cartRepository;
    private final StoreCatalogGateway storeCatalog;

    @Override
    @Transactional(readOnly = true)
    public Cart getCart(ProfileId profileId) {
        return getOrCreateCart(profileId);
    }

    @Override
    @Transactional
    public Cart addToCart(ProfileId profileId, ItemId itemId, int quantity) {
        // The snapshot is the cross-store integrity anchor: storeId and price
        // MUST come from store-service, never from the client request
        // (ADR 0002 — see docs/decisions/0002-cart-cross-store-prevention.md).
        MenuItemSnapshot menuItem = storeCatalog.getMenuItem(itemId);

        Cart cart = getOrCreateCart(profileId);
        cart.addItem(menuItem, quantity);
        return cartRepository.save(cart);
    }

    @Override
    @Transactional
    public Cart updateQuantity(ProfileId profileId, ItemId itemId, int quantity) {
        if (quantity < 1) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.INVALID_REQUEST, "Quantity must be at least 1");
        }

        Cart cart = requireCart(profileId);
        try {
            cart.changeItemQuantity(itemId, quantity);
        } catch (CartItemNotFoundException e) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.ENTITY_NOT_FOUND, "Item not found in cart");
        }
        return cartRepository.save(cart);
    }

    @Override
    @Transactional
    public Cart removeFromCart(ProfileId profileId, ItemId itemId) {
        Cart cart = requireCart(profileId);
        cart.removeItem(itemId);
        return cartRepository.save(cart);
    }

    @Override
    @Transactional
    public void clearCart(ProfileId profileId) {
        Cart cart = requireCart(profileId);
        cart.clear();
        cartRepository.save(cart);
    }

    @Override
    @Transactional
    public void clearCartIfPresent(ProfileId profileId) {
        cartRepository.findByProfileId(profileId).ifPresent(cart -> {
            cart.clear();
            cartRepository.save(cart);
        });
    }

    @Override
    @Transactional
    public int applyMenuItemUpdate(ItemId itemId, String name, Money price, String imageUrl) {
        int updated = 0;
        for (Cart cart : cartRepository.findAllContainingItem(itemId)) {
            updated += cart.applyCatalogUpdate(itemId, name, price, imageUrl);
            cartRepository.save(cart);
        }
        return updated;
    }

    @Override
    @Transactional
    public int removeItemFromAllCarts(ItemId itemId) {
        int removed = 0;
        for (Cart cart : cartRepository.findAllContainingItem(itemId)) {
            removed += cart.removeItem(itemId);
            cartRepository.save(cart);
        }
        return removed;
    }

    private Cart getOrCreateCart(ProfileId profileId) {
        return cartRepository.findByProfileId(profileId)
                .orElseGet(() -> cartRepository.save(Cart.createFor(profileId)));
    }

    private Cart requireCart(ProfileId profileId) {
        return cartRepository.findByProfileId(profileId)
                .orElseThrow(() -> FoodWiseException.errorWithDescription(
                        FoodWiseErrorCode.ENTITY_NOT_FOUND, "Cart not found"));
    }
}
