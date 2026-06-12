package kh.karazin.foodwise.cart.adapter.out.client;

import kh.karazin.foodwise.cart.application.port.out.StoreCatalogGateway;
import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;
import kh.karazin.foodwise.cart.domain.StoreId;
import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Adapter implementing the {@link StoreCatalogGateway} outbound port on top
 * of the circuit-breaker-protected {@link StoreServiceClient}.
 *
 * <p>The incomplete-payload guard lives here — deliberately outside the
 * circuit breaker — so a data-corruption response from store-service
 * surfaces with its own diagnostic message instead of being rewritten by
 * the breaker fallback. The domain only ever receives a complete
 * {@link MenuItemSnapshot}.
 */
@Component
@RequiredArgsConstructor
class StoreCatalogAdapter implements StoreCatalogGateway {

    private final StoreServiceClient storeServiceClient;

    @Override
    public MenuItemSnapshot getMenuItem(ItemId itemId) {
        InternalMenuItemDto item = storeServiceClient.getMenuItem(itemId.value());

        // storeId is the cross-store integrity anchor: it MUST come from
        // store-service, never from the client request (ADR 0002 — see
        // docs/decisions/0002-cart-cross-store-prevention.md).
        if (item.name() == null || item.price() == null || item.storeId() == null) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.SERVICE_UNAVAILABLE,
                    "Incomplete menu item payload from store-service: " + itemId.value());
        }

        return new MenuItemSnapshot(
                itemId,
                item.name(),
                item.price(),
                new StoreId(item.storeId()),
                item.imageUrl());
    }
}
