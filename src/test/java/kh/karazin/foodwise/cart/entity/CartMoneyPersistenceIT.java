package kh.karazin.foodwise.cart.entity;

import kh.karazin.foodwise.cart.repository.CartRepository;
import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Persistence integration test: saves a cart with a {@link Money}-priced item and
 * reads it back, asserting that the embedded Money columns round-trip correctly
 * and that the computed total reflects the persisted data.
 *
 * <p>Runs Flyway migrations against a real PostgreSQL container, validating that
 * the V1 schema (price_amount_minor / price_currency / total_price_amount_minor /
 * total_price_currency) matches the Hibernate mapping.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "internal.service.secret=test-internal-secret",
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.kafka.KafkaAutoConfiguration"
})
class CartMoneyPersistenceIT {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withReuse(true);

    private static final Currency UAH = Currency.getInstance("UAH");

    @Autowired
    private CartRepository cartRepository;

    @Test
    @Transactional
    @DisplayName("Money price and totalPrice round-trip through the database")
    void cartItemMoney_roundTripsCorrectly() {
        Money itemPrice = Money.ofMajor(new BigDecimal("150.00"), UAH);

        CartItemEntity item = CartItemEntity.builder()
                .itemId("menu-item-persist-test")
                .name("Cappuccino")
                .price(itemPrice)
                .quantity(2)
                .storeId(UUID.randomUUID())
                .build();

        CartEntity cart = CartEntity.builder()
                .profileId(UUID.randomUUID())
                .build();
        item.setCart(cart);
        cart.getItems().add(item);
        cart.setTotalPrice(cart.getTotalPrice());

        CartEntity saved = cartRepository.save(cart);
        cartRepository.flush();

        CartEntity loaded = cartRepository.findById(saved.getId()).orElseThrow();

        // Item price round-trips
        assertThat(loaded.getItems()).hasSize(1);
        CartItemEntity loadedItem = loaded.getItems().get(0);
        assertThat(loadedItem.getPrice()).isEqualTo(itemPrice);
        assertThat(loadedItem.getPrice().amountMinor()).isEqualTo(15000L);
        assertThat(loadedItem.getPrice().currency()).isEqualTo(UAH);

        // Computed total = 2 × 150.00 = 300.00 UAH
        Money expectedTotal = Money.ofMajor(new BigDecimal("300.00"), UAH);
        assertThat(loaded.getTotalPrice()).isEqualTo(expectedTotal);

        // Persisted total_price_amount_minor column reflects the computed value
        assertThat(saved.getTotalPrice().amountMinor()).isEqualTo(30000L);
        assertThat(saved.getTotalPrice().currency()).isEqualTo(UAH);
    }
}
