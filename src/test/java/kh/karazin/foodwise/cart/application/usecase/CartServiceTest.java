package kh.karazin.foodwise.cart.application.usecase;

import kh.karazin.foodwise.cart.application.port.out.CartRepository;
import kh.karazin.foodwise.cart.application.port.out.StoreCatalogGateway;
import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.cart.domain.StoreId;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the {@link CartService} use cases.
 *
 * <p>Focus: cross-store integrity — the {@code storeId} written on a cart item
 * must come from the authoritative store-service snapshot, not from any value
 * the client supplied — and the translation of domain failures into the
 * service-level {@link FoodWiseException} contract.
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock private CartRepository cartRepository;
    @Mock private StoreCatalogGateway storeCatalog;

    @InjectMocks private CartService cartService;

    @Nested
    @DisplayName("addToCart — storeId server-side resolution (Pack 1, task 1.5)")
    class StoreIdResolution {

        @Test
        @DisplayName("writes the snapshot storeId on the cart item, ignoring any client-supplied value")
        void addToCart_setsCartItemStoreIdFromSnapshot_ignoringRequest() {
            ProfileId userId = new ProfileId(UUID.randomUUID());
            StoreId authoritativeStoreId = new StoreId(UUID.randomUUID());

            ItemId itemId = new ItemId("menu-item-42");
            // price = 150.00 UAH
            MenuItemSnapshot menuItem = new MenuItemSnapshot(
                    itemId, "Espresso", Money.ofMajor(new BigDecimal("150"), UAH),
                    authoritativeStoreId, "/images/espresso.png");

            when(storeCatalog.getMenuItem(itemId)).thenReturn(menuItem);
            when(cartRepository.findByProfileId(userId)).thenReturn(Optional.empty());
            when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Cart result = cartService.addToCart(userId, itemId, 2);

            assertThat(result.items()).hasSize(1);
            // The cart item's storeId MUST match the value returned by store-service.
            // Before the fix, this assertion failed because the client-supplied storeId
            // was used directly, opening a cross-store cart vulnerability.
            assertThat(result.items().get(0).storeId()).isEqualTo(authoritativeStoreId);
            // Price passes through from store-service as Money, untouched
            assertThat(result.items().get(0).price()).isEqualTo(Money.ofMajor(new BigDecimal("150"), UAH));
            // Total = 2 × 150.00 UAH = 300.00 UAH
            assertThat(result.totalPrice()).isEqualTo(Money.ofMajor(new BigDecimal("300"), UAH));
        }
    }

    @Nested
    @DisplayName("updateQuantity — error contract translation")
    class UpdateQuantityErrors {

        @Test
        @DisplayName("rejects quantity below 1 with INVALID_REQUEST before touching the cart")
        void updateQuantity_rejectsQuantityBelowOne() {
            ProfileId userId = new ProfileId(UUID.randomUUID());

            assertThatThrownBy(() -> cartService.updateQuantity(userId, new ItemId("item-1"), 0))
                    .isInstanceOf(FoodWiseException.class)
                    .extracting(e -> ((FoodWiseException) e).getErrorDetails().message())
                    .isEqualTo(FoodWiseErrorCode.INVALID_REQUEST.getMessage());

            verify(cartRepository, never()).findByProfileId(any());
        }

        @Test
        @DisplayName("translates a missing cart into ENTITY_NOT_FOUND")
        void updateQuantity_throwsWhenCartMissing() {
            ProfileId userId = new ProfileId(UUID.randomUUID());
            when(cartRepository.findByProfileId(userId)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> cartService.updateQuantity(userId, new ItemId("item-1"), 2))
                    .isInstanceOf(FoodWiseException.class)
                    .extracting(e -> ((FoodWiseException) e).getErrorDetails().message())
                    .isEqualTo(FoodWiseErrorCode.ENTITY_NOT_FOUND.getMessage());
        }

        @Test
        @DisplayName("translates the domain CartItemNotFoundException into ENTITY_NOT_FOUND")
        void updateQuantity_throwsWhenItemMissingInCart() {
            ProfileId userId = new ProfileId(UUID.randomUUID());
            when(cartRepository.findByProfileId(userId))
                    .thenReturn(Optional.of(Cart.createFor(userId)));

            assertThatThrownBy(() -> cartService.updateQuantity(userId, new ItemId("ghost"), 2))
                    .isInstanceOf(FoodWiseException.class)
                    .extracting(e -> ((FoodWiseException) e).getErrorDetails().message())
                    .isEqualTo(FoodWiseErrorCode.ENTITY_NOT_FOUND.getMessage());

            verify(cartRepository, never()).save(any());
        }
    }
}
