package kh.karazin.foodwise.cart.dto;

import kh.karazin.foodwise.common.money.Money;

import java.util.UUID;

/**
 * DTO representing a cart item.
 */
public record CartItemDto(
        UUID id,
        String itemId,
        String name,
        Money price,
        int quantity,
        UUID storeId,
        String imageUrl
) {}
