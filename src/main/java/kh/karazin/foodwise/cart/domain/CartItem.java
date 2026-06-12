package kh.karazin.foodwise.cart.domain;

import kh.karazin.foodwise.common.money.Money;

import java.util.Objects;

/**
 * A single line inside a {@link Cart}: a catalog listing with the
 * server-resolved name, price and store ownership captured at add time,
 * plus a mutable quantity.
 *
 * <p>All state changes go through the owning {@link Cart} aggregate;
 * the mutators here are deliberately package-private.
 */
public class CartItem {

    /** Null until the line is persisted; assigned by the persistence adapter. */
    private final CartItemId id;
    private final ItemId itemId;
    private final StoreId storeId;
    private String name;
    private Money price;
    private String imageUrl;
    private int quantity;

    private CartItem(CartItemId id, ItemId itemId, String name, Money price,
                     int quantity, StoreId storeId, String imageUrl) {
        this.id = id;
        this.itemId = Objects.requireNonNull(itemId, "itemId");
        this.name = Objects.requireNonNull(name, "name");
        this.price = Objects.requireNonNull(price, "price");
        this.quantity = requirePositive(quantity);
        this.storeId = Objects.requireNonNull(storeId, "storeId");
        this.imageUrl = imageUrl;
    }

    /** Creates a new, not-yet-persisted line from an authoritative catalog snapshot. */
    static CartItem newLine(MenuItemSnapshot snapshot, int quantity) {
        return new CartItem(null, snapshot.itemId(), snapshot.name(), snapshot.price(),
                quantity, snapshot.storeId(), snapshot.imageUrl());
    }

    /** Restores a persisted line; used by the persistence adapter. */
    public static CartItem restore(CartItemId id, ItemId itemId, String name, Money price,
                                   int quantity, StoreId storeId, String imageUrl) {
        Objects.requireNonNull(id, "id");
        return new CartItem(id, itemId, name, price, quantity, storeId, imageUrl);
    }

    void increaseQuantity(int delta) {
        this.quantity = requirePositive(quantity + delta);
    }

    void changeQuantity(int newQuantity) {
        this.quantity = requirePositive(newQuantity);
    }

    void applyCatalogUpdate(String name, Money price, String imageUrl) {
        this.name = Objects.requireNonNull(name, "name");
        this.price = Objects.requireNonNull(price, "price");
        this.imageUrl = imageUrl;
    }

    Money lineTotal() {
        return price.times(quantity);
    }

    private static int requirePositive(int quantity) {
        if (quantity < 1) {
            throw new IllegalArgumentException("quantity must be >= 1, got " + quantity);
        }
        return quantity;
    }

    public CartItemId id() {
        return id;
    }

    public ItemId itemId() {
        return itemId;
    }

    public String name() {
        return name;
    }

    public Money price() {
        return price;
    }

    public int quantity() {
        return quantity;
    }

    public StoreId storeId() {
        return storeId;
    }

    public String imageUrl() {
        return imageUrl;
    }
}
