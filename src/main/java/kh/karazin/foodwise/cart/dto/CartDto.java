package kh.karazin.foodwise.cart.dto;

import kh.karazin.foodwise.common.money.Money;

import java.util.List;
import java.util.UUID;

/**
 * DTO representing a cart response.
 */
public record CartDto(
        UUID cartId,
        List<CartItemDto> items,
        Money totalPrice,
        int itemCount
) {}
