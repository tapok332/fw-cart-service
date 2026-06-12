package kh.karazin.foodwise.cart.adapter.in.rest;

import jakarta.validation.Valid;
import kh.karazin.foodwise.cart.application.port.in.ManageCartUseCase;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.ProfileId;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST adapter for cart operations.
 * All endpoints require the X-User-Id header for authentication.
 */
@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private final ManageCartUseCase manageCart;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> getCart(
            @RequestHeader("X-User-Id") String userId) {
        var cart = manageCart.getCart(parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(CartRestMapper.toDto(cart)));
    }

    @PostMapping("/items")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> addToCart(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody AddToCartRequest request) {
        var cart = manageCart.addToCart(
                parseUserId(userId), new ItemId(request.itemId()), request.quantity());
        return ResponseEntity.ok(ApiResponse.success(CartRestMapper.toDto(cart)));
    }

    @PutMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> updateQuantity(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String itemId,
            @RequestParam int quantity) {
        var cart = manageCart.updateQuantity(
                parseUserId(userId), new ItemId(itemId), quantity);
        return ResponseEntity.ok(ApiResponse.success(CartRestMapper.toDto(cart)));
    }

    @DeleteMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> removeFromCart(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String itemId) {
        var cart = manageCart.removeFromCart(parseUserId(userId), new ItemId(itemId));
        return ResponseEntity.ok(ApiResponse.success(CartRestMapper.toDto(cart)));
    }

    @DeleteMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> clearCart(
            @RequestHeader("X-User-Id") String userId) {
        manageCart.clearCart(parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    private ProfileId parseUserId(String userId) {
        try {
            return new ProfileId(UUID.fromString(userId));
        } catch (IllegalArgumentException e) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.INVALID_REQUEST, "Invalid X-User-Id header format");
        }
    }
}
