package kh.karazin.foodwise.cart.entity;

import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the single-currency invariant on {@link CartEntity#getTotalPrice()}.
 *
 * <p>The computed total sums item.price × item.quantity across all items.
 * Mixed-currency carts are illegal — {@link Money#plus} enforces this invariant
 * by throwing {@link IllegalArgumentException}.
 */
class CartEntityMoneyTest {

    private static final Currency UAH = Currency.getInstance("UAH");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Test
    @DisplayName("getTotalPrice sums item prices correctly across multiple items")
    void getTotalPrice_sumsAllItemPrices() {
        // 2 × 150.00 UAH  +  1 × 300.00 UAH  =  600.00 UAH
        CartItemEntity item1 = itemOf(Money.ofMajor(new BigDecimal("150.00"), UAH), 2);
        CartItemEntity item2 = itemOf(Money.ofMajor(new BigDecimal("300.00"), UAH), 1);

        CartEntity cart = cartWithItems(item1, item2);

        Money total = cart.getTotalPrice();

        assertThat(total).isEqualTo(Money.ofMajor(new BigDecimal("600.00"), UAH));
    }

    @Test
    @DisplayName("getTotalPrice returns zero UAH for an empty cart")
    void getTotalPrice_returnsZeroForEmptyCart() {
        CartEntity cart = CartEntity.builder().profileId(UUID.randomUUID()).build();

        assertThat(cart.getTotalPrice()).isEqualTo(Money.ofMinor(0L, UAH));
    }

    @Test
    @DisplayName("getTotalPrice throws IllegalArgumentException when items mix UAH and JPY")
    void getTotalPrice_throwsOnMixedCurrencies() {
        CartItemEntity uahItem = itemOf(Money.ofMajor(new BigDecimal("150.00"), UAH), 1);
        CartItemEntity jpyItem = itemOf(Money.ofMinor(2000L, JPY), 1);

        CartEntity cart = cartWithItems(uahItem, jpyItem);

        assertThatThrownBy(cart::getTotalPrice)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("currency mismatch");
    }

    // ─── helpers ──────────────────────────────────────────────────────────────

    private static CartItemEntity itemOf(Money price, int quantity) {
        return CartItemEntity.builder()
                .itemId("item-" + UUID.randomUUID())
                .name("Test Item")
                .price(price)
                .quantity(quantity)
                .storeId(UUID.randomUUID())
                .build();
    }

    private static CartEntity cartWithItems(CartItemEntity... items) {
        CartEntity cart = CartEntity.builder()
                .profileId(UUID.randomUUID())
                .build();
        for (CartItemEntity item : items) {
            item.setCart(cart);
            cart.getItems().add(item);
        }
        return cart;
    }
}
