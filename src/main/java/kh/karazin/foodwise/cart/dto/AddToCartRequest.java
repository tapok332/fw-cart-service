package kh.karazin.foodwise.cart.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Request DTO for adding an item to the cart.
 *
 * <p>{@code storeId} is intentionally NOT accepted from the client (Pack 1,
 * task 1.5). It is resolved server-side from the authoritative store-service
 * response in {@link kh.karazin.foodwise.cart.service.CartService#addToCart}
 * to prevent cross-store carts and any related order-validation bypass.
 * See {@code docs/decisions/0002-cart-cross-store-prevention.md}.
 */
public record AddToCartRequest(
        @NotBlank(message = "Item ID is required")
        String itemId,

        @Min(value = 1, message = "Quantity must be at least 1")
        int quantity
) {}
