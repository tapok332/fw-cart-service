package kh.karazin.foodwise.cart.domain;

import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the {@link Cart} aggregate: total computation with the
 * single-currency invariant (migrated from the former CartEntityMoneyTest)
 * and the line-merging / mutation behavior that moved into the domain
 * during the hexagonal refactor.
 */
class CartTest {

    private static final Currency UAH = Currency.getInstance("UAH");
    private static final Currency JPY = Currency.getInstance("JPY");

    @Nested
    @DisplayName("totalPrice")
    class TotalPrice {

        @Test
        @DisplayName("sums item prices correctly across multiple items")
        void totalPrice_sumsAllItemPrices() {
            // 2 × 150.00 UAH  +  1 × 300.00 UAH  =  600.00 UAH
            Cart cart = emptyCart();
            cart.addItem(snapshotOf("item-1", Money.ofMajor(new BigDecimal("150.00"), UAH)), 2);
            cart.addItem(snapshotOf("item-2", Money.ofMajor(new BigDecimal("300.00"), UAH)), 1);

            assertThat(cart.totalPrice()).isEqualTo(Money.ofMajor(new BigDecimal("600.00"), UAH));
        }

        @Test
        @DisplayName("returns zero UAH for an empty cart")
        void totalPrice_returnsZeroForEmptyCart() {
            assertThat(emptyCart().totalPrice()).isEqualTo(Money.ofMinor(0L, UAH));
        }

        @Test
        @DisplayName("throws IllegalArgumentException when items mix UAH and JPY")
        void totalPrice_throwsOnMixedCurrencies() {
            Cart cart = emptyCart();
            cart.addItem(snapshotOf("item-uah", Money.ofMajor(new BigDecimal("150.00"), UAH)), 1);
            cart.addItem(snapshotOf("item-jpy", Money.ofMinor(2000L, JPY)), 1);

            assertThatThrownBy(cart::totalPrice)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("currency mismatch");
        }
    }

    @Nested
    @DisplayName("addItem")
    class AddItem {

        @Test
        @DisplayName("merges quantity into the existing line when the listing is already in the cart")
        void addItem_mergesQuantityForSameListing() {
            Cart cart = emptyCart();
            MenuItemSnapshot snapshot = snapshotOf("item-1", Money.ofMinor(15000L, UAH));

            cart.addItem(snapshot, 2);
            cart.addItem(snapshot, 3);

            assertThat(cart.items()).hasSize(1);
            assertThat(cart.items().get(0).quantity()).isEqualTo(5);
            assertThat(cart.itemCount()).isEqualTo(5);
        }

        @Test
        @DisplayName("keeps the originally captured price when merging (no silent reprice)")
        void addItem_keepsCapturedPriceOnMerge() {
            Cart cart = emptyCart();
            Money originalPrice = Money.ofMinor(15000L, UAH);
            cart.addItem(snapshotOf("item-1", originalPrice), 1);

            cart.addItem(snapshotOf("item-1", Money.ofMinor(99900L, UAH)), 1);

            assertThat(cart.items().get(0).price()).isEqualTo(originalPrice);
        }

        @Test
        @DisplayName("appends a new line carrying the server-resolved storeId from the snapshot")
        void addItem_appendsLineWithSnapshotStoreId() {
            Cart cart = emptyCart();
            StoreId authoritativeStoreId = new StoreId(UUID.randomUUID());
            MenuItemSnapshot snapshot = new MenuItemSnapshot(
                    new ItemId("item-1"), "Espresso", Money.ofMinor(15000L, UAH),
                    authoritativeStoreId, "/images/espresso.png");

            cart.addItem(snapshot, 2);

            assertThat(cart.items()).hasSize(1);
            assertThat(cart.items().get(0).storeId()).isEqualTo(authoritativeStoreId);
        }
    }

    @Nested
    @DisplayName("mutations")
    class Mutations {

        @Test
        @DisplayName("changeItemQuantity throws CartItemNotFoundException for an absent listing")
        void changeItemQuantity_throwsForAbsentListing() {
            Cart cart = emptyCart();

            assertThatThrownBy(() -> cart.changeItemQuantity(new ItemId("ghost"), 3))
                    .isInstanceOf(CartItemNotFoundException.class);
        }

        @Test
        @DisplayName("removeItem reports the number of removed lines and is a no-op for absent listings")
        void removeItem_reportsRemovedCount() {
            Cart cart = emptyCart();
            cart.addItem(snapshotOf("item-1", Money.ofMinor(15000L, UAH)), 1);

            assertThat(cart.removeItem(new ItemId("item-1"))).isEqualTo(1);
            assertThat(cart.removeItem(new ItemId("item-1"))).isZero();
            assertThat(cart.items()).isEmpty();
        }

        @Test
        @DisplayName("clear empties the cart and the total falls back to zero UAH")
        void clear_emptiesCart() {
            Cart cart = emptyCart();
            cart.addItem(snapshotOf("item-1", Money.ofMinor(15000L, UAH)), 2);

            cart.clear();

            assertThat(cart.items()).isEmpty();
            assertThat(cart.totalPrice()).isEqualTo(Money.ofMinor(0L, UAH));
            assertThat(cart.itemCount()).isZero();
        }

        @Test
        @DisplayName("applyCatalogUpdate rewrites name/price/image of matching lines, keeping quantity")
        void applyCatalogUpdate_rewritesMatchingLines() {
            Cart cart = emptyCart();
            cart.addItem(snapshotOf("item-1", Money.ofMinor(15000L, UAH)), 2);
            Money newPrice = Money.ofMinor(18000L, UAH);

            int updated = cart.applyCatalogUpdate(new ItemId("item-1"), "Renamed", newPrice, "/new.png");

            assertThat(updated).isEqualTo(1);
            CartItem line = cart.items().get(0);
            assertThat(line.name()).isEqualTo("Renamed");
            assertThat(line.price()).isEqualTo(newPrice);
            assertThat(line.imageUrl()).isEqualTo("/new.png");
            assertThat(line.quantity()).isEqualTo(2);
        }
    }

    // ─── helpers ──────────────────────────────────────────────────────────────

    private static Cart emptyCart() {
        return Cart.createFor(new ProfileId(UUID.randomUUID()));
    }

    private static MenuItemSnapshot snapshotOf(String itemId, Money price) {
        return new MenuItemSnapshot(
                new ItemId(itemId), "Test Item", price, new StoreId(UUID.randomUUID()), null);
    }
}
