package kh.karazin.foodwise.cart.controller;

import jakarta.validation.Valid;
import kh.karazin.foodwise.cart.dto.AddToCartRequest;
import kh.karazin.foodwise.cart.dto.CartDto;
import kh.karazin.foodwise.cart.service.CartService;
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
 * REST controller for cart operations.
 * All endpoints require the X-User-Id header for authentication.
 */
@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> getCart(
            @RequestHeader("X-User-Id") String userId) {
        CartDto cart = cartService.getCart(parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(cart));
    }

    @PostMapping("/items")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> addToCart(
            @RequestHeader("X-User-Id") String userId,
            @Valid @RequestBody AddToCartRequest request) {
        CartDto cart = cartService.addToCart(request, parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(cart));
    }

    @PutMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> updateQuantity(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String itemId,
            @RequestParam int quantity) {
        CartDto cart = cartService.updateQuantity(itemId, quantity, parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(cart));
    }

    @DeleteMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CartDto>> removeFromCart(
            @RequestHeader("X-User-Id") String userId,
            @PathVariable String itemId) {
        CartDto cart = cartService.removeFromCart(itemId, parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(cart));
    }

    @DeleteMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> clearCart(
            @RequestHeader("X-User-Id") String userId) {
        cartService.clearCart(parseUserId(userId));
        return ResponseEntity.ok(ApiResponse.success(null));
    }

    private UUID parseUserId(String userId) {
        try {
            return UUID.fromString(userId);
        } catch (IllegalArgumentException e) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.INVALID_REQUEST, "Invalid X-User-Id header format");
        }
    }
}
