package kh.karazin.foodwise.cart.adapter.out.persistence;

import kh.karazin.foodwise.cart.application.port.out.CartRepository;
import kh.karazin.foodwise.cart.domain.Cart;
import kh.karazin.foodwise.cart.domain.CartItem;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.cart.domain.StoreId;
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
 * Persistence integration test: saves a domain cart with a {@link Money}-priced
 * item through the {@link CartRepository} port and reads it back, asserting that
 * the embedded Money columns round-trip correctly and that the denormalized
 * total written by the persistence adapter reflects the domain-computed value.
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

    @Autowired
    private CartJpaRepository cartJpaRepository;

    @Test
    @Transactional
    @DisplayName("Money price and totalPrice round-trip through the database")
    void cartItemMoney_roundTripsCorrectly() {
        ProfileId profileId = new ProfileId(UUID.randomUUID());
        Money itemPrice = Money.ofMajor(new BigDecimal("150.00"), UAH);

        Cart cart = Cart.createFor(profileId);
        cart.addItem(new MenuItemSnapshot(
                new ItemId("menu-item-persist-test"), "Cappuccino", itemPrice,
                new StoreId(UUID.randomUUID()), null), 2);

        Cart saved = cartRepository.save(cart);
        cartJpaRepository.flush();

        Cart loaded = cartRepository.findByProfileId(profileId).orElseThrow();

        // Item price round-trips
        assertThat(loaded.items()).hasSize(1);
        CartItem loadedItem = loaded.items().get(0);
        assertThat(loadedItem.id()).isNotNull();
        assertThat(loadedItem.price()).isEqualTo(itemPrice);
        assertThat(loadedItem.price().amountMinor()).isEqualTo(15000L);
        assertThat(loadedItem.price().currency()).isEqualTo(UAH);

        // Domain-computed total = 2 × 150.00 = 300.00 UAH
        Money expectedTotal = Money.ofMajor(new BigDecimal("300.00"), UAH);
        assertThat(loaded.totalPrice()).isEqualTo(expectedTotal);

        // Persisted total_price_amount_minor column reflects the computed value
        CartEntity savedEntity = cartJpaRepository.findById(saved.id().value()).orElseThrow();
        assertThat(savedEntity.getTotalPrice().amountMinor()).isEqualTo(30000L);
        assertThat(savedEntity.getTotalPrice().currency()).isEqualTo(UAH);
    }
}
