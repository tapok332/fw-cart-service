package kh.karazin.foodwise.cart.adapter.in.rest;

import kh.karazin.foodwise.common.money.Money;

import java.util.UUID;

/**
 * Wire DTO representing a cart item.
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
