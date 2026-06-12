package kh.karazin.foodwise.cart.service;

import kh.karazin.foodwise.cart.dto.AddToCartRequest;
import kh.karazin.foodwise.cart.dto.CartDto;
import kh.karazin.foodwise.cart.entity.CartEntity;
import kh.karazin.foodwise.cart.repository.CartItemRepository;
import kh.karazin.foodwise.cart.repository.CartRepository;
import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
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
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link CartService} business logic.
 *
 * <p>Focus: cross-store integrity — the {@code storeId} written on a cart item
 * must come from the authoritative store-service response, not from any value
 * the client supplied.
 *
 * <p>InternalMenuItemDto.price is a {@link Money} value object carrying the
 * item's amount and currency.
 */
@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock private CartRepository cartRepository;
    @Mock private CartItemRepository cartItemRepository;
    @Mock private StoreServiceClient storeServiceClient;

    @InjectMocks private CartService cartService;

    @Nested
    @DisplayName("addToCart — storeId server-side resolution (Pack 1, task 1.5)")
    class StoreIdResolution {

        @Test
        @DisplayName("writes menuItem.storeId() on the cart item, ignoring any client-supplied value")
        void addToCart_setsCartItemStoreIdFromMenuItem_ignoringRequest() {
            UUID userId = UUID.randomUUID();
            UUID authoritativeStoreId = UUID.randomUUID();

            String itemId = "menu-item-42";
            // price = 150.00 UAH
            InternalMenuItemDto menuItem = new InternalMenuItemDto(
                    UUID.randomUUID(), "Espresso", Money.ofMajor(new BigDecimal("150"), UAH),
                    "/images/espresso.png", authoritativeStoreId, Boolean.TRUE);

            when(storeServiceClient.getMenuItem(itemId)).thenReturn(menuItem);
            when(cartRepository.findByProfileId(userId)).thenReturn(Optional.empty());
            when(cartRepository.save(any(CartEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

            CartDto result = cartService.addToCart(new AddToCartRequest(itemId, 2), userId);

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

        @Test
        @DisplayName("rejects when store-service returns a menuItem with no storeId (data corruption guard)")
        void addToCart_throwsWhenMenuItemMissingStoreId() {
            UUID userId = UUID.randomUUID();
            String itemId = "menu-item-43";
            InternalMenuItemDto menuItemWithoutStore = new InternalMenuItemDto(
                    UUID.randomUUID(), "Latte", Money.ofMajor(new BigDecimal("90"), UAH),
                    null, /* storeId = */ null, Boolean.TRUE);

            when(storeServiceClient.getMenuItem(itemId)).thenReturn(menuItemWithoutStore);

            assertThatThrownBy(() -> cartService.addToCart(new AddToCartRequest(itemId, 1), userId))
                    .isInstanceOf(FoodWiseException.class)
                    .extracting(e -> ((FoodWiseException) e).getErrorDetails().message())
                    .isEqualTo(FoodWiseErrorCode.SERVICE_UNAVAILABLE.getMessage());
        }
    }
}
