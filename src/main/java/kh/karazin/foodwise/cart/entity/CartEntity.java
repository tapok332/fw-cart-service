package kh.karazin.foodwise.cart.entity;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import kh.karazin.foodwise.common.money.Money;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.UUID;

/**
 * Entity representing a shopping cart.
 */
@Entity
@Table(name = "carts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CartEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CartItemEntity> items = new ArrayList<>();

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amountMinor", column = @Column(name = "total_price_amount_minor", nullable = false)),
            @AttributeOverride(name = "currency",    column = @Column(name = "total_price_currency",    nullable = false, length = 3))
    })
    @Builder.Default
    private Money totalPrice = Money.ofMinor(0L, Currency.getInstance("UAH"));

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private Instant updatedAt = Instant.now();

    /**
     * Computes the total price by summing item.price × item.quantity across all cart items.
     * An empty cart returns zero UAH. Mixed-currency items cause Money.plus to throw
     * IllegalArgumentException, enforcing the single-currency invariant.
     */
    public Money getTotalPrice() {
        // Empty-cart identity: zero UAH. Non-empty carts reduce over each item's
        // real currency, so the identity only ever surfaces for an empty cart.
        return items.stream()
                .map(i -> i.getPrice().times(i.getQuantity()))
                .reduce(Money.ofMinor(0L, Currency.getInstance("UAH")), Money::plus);
    }

    /**
     * Returns the total number of items in the cart.
     */
    public int getItemCount() {
        return items.stream()
                .mapToInt(CartItemEntity::getQuantity)
                .sum();
    }
}
