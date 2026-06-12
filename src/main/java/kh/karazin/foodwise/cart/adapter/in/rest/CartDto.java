package kh.karazin.foodwise.cart.adapter.in.rest;

import kh.karazin.foodwise.common.money.Money;

import java.util.List;
import java.util.UUID;

/**
 * Wire DTO representing a cart response.
 */
public record CartDto(
        UUID cartId,
        List<CartItemDto> items,
        Money totalPrice,
        int itemCount
) {}
