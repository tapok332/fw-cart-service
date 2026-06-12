package kh.karazin.foodwise.cart.domain;

import kh.karazin.foodwise.common.money.Money;

import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Shopping cart aggregate root.
 *
 * <p>Owns the cart invariants:
 * <ul>
 *   <li><b>Server-resolved data only</b> — items enter the cart exclusively
 *       through {@link #addItem(MenuItemSnapshot, int)}, so name, price and
 *       {@code storeId} always come from the authoritative store-service
 *       snapshot, never from the client (ADR 0002, ADR 0005).</li>
 *   <li><b>Line merging</b> — adding an already-present listing increments
 *       the existing line's quantity instead of creating a duplicate.</li>
 *   <li><b>Single currency</b> — {@link #totalPrice()} reduces over
 *       {@link Money#plus}, which rejects mixed-currency carts.</li>
 * </ul>
 */
public class Cart {

    private static final Currency DEFAULT_CURRENCY = Currency.getInstance("UAH");

    /** Null until the cart is persisted; assigned by the persistence adapter. */
    private final CartId id;
    private final ProfileId profileId;
    private final List<CartItem> items;

    private Cart(CartId id, ProfileId profileId, List<CartItem> items) {
        this.id = id;
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.items = new ArrayList<>(items);
    }

    /** Creates a new, empty, not-yet-persisted cart for the given profile. */
    public static Cart createFor(ProfileId profileId) {
        return new Cart(null, profileId, List.of());
    }

    /** Restores a persisted cart; used by the persistence adapter. */
    public static Cart restore(CartId id, ProfileId profileId, List<CartItem> items) {
        Objects.requireNonNull(id, "id");
        return new Cart(id, profileId, items);
    }

    /**
     * Adds a catalog listing to the cart from its authoritative snapshot.
     * If a line for the same listing already exists, its quantity is
     * incremented and the previously captured name/price are kept.
     */
    public void addItem(MenuItemSnapshot snapshot, int quantity) {
        Optional<CartItem> existing = findLine(snapshot.itemId());
        if (existing.isPresent()) {
            existing.get().increaseQuantity(quantity);
        } else {
            items.add(CartItem.newLine(snapshot, quantity));
        }
    }

    /**
     * Removes every line referencing the given listing.
     * Removing an absent listing is a no-op.
     *
     * @return number of lines removed
     */
    public int removeItem(ItemId itemId) {
        int before = items.size();
        items.removeIf(item -> item.itemId().equals(itemId));
        return before - items.size();
    }

    /**
     * Sets the quantity of the line referencing the given listing.
     *
     * @throws CartItemNotFoundException if the listing is not in the cart
     */
    public void changeItemQuantity(ItemId itemId, int quantity) {
        CartItem item = findLine(itemId)
                .orElseThrow(() -> new CartItemNotFoundException(itemId));
        item.changeQuantity(quantity);
    }

    /** Removes all lines from the cart. */
    public void clear() {
        items.clear();
    }

    /**
     * Propagates a catalog update (name, price, image) to every line
     * referencing the given listing. Quantity is untouched.
     *
     * @return number of lines updated
     */
    public int applyCatalogUpdate(ItemId itemId, String name, Money price, String imageUrl) {
        int updated = 0;
        for (CartItem item : items) {
            if (item.itemId().equals(itemId)) {
                item.applyCatalogUpdate(name, price, imageUrl);
                updated++;
            }
        }
        return updated;
    }

    /**
     * Computes the cart total as the sum of line totals (price × quantity).
     * An empty cart totals zero {@code UAH}; non-empty carts reduce over each
     * line's real currency, and mixed currencies fail in {@link Money#plus}.
     */
    public Money totalPrice() {
        return items.stream()
                .map(CartItem::lineTotal)
                .reduce(Money.ofMinor(0L, DEFAULT_CURRENCY), Money::plus);
    }

    /** Total number of units across all lines. */
    public int itemCount() {
        return items.stream()
                .mapToInt(CartItem::quantity)
                .sum();
    }

    private Optional<CartItem> findLine(ItemId itemId) {
        return items.stream()
                .filter(item -> item.itemId().equals(itemId))
                .findFirst();
    }

    public CartId id() {
        return id;
    }

    public ProfileId profileId() {
        return profileId;
    }

    /** Read-only view of the cart lines, in persistence order. */
    public List<CartItem> items() {
        return List.copyOf(items);
    }
}
