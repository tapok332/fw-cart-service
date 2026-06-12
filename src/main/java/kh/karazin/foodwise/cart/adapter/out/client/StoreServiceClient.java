package kh.karazin.foodwise.cart.adapter.out.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Client for communicating with the store-service to validate menu items.
 *
 * <p>Everything thrown inside {@link #getMenuItem} is rewritten by the
 * circuit-breaker fallback; payload-content guards that must surface their
 * own error message live one level up in {@code StoreCatalogAdapter},
 * outside the breaker.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class StoreServiceClient {

    private final RestClient storeRestClient;

    /**
     * Fetches menu item info from store-service.
     *
     * @param itemId the menu item identifier
     * @return typed menu item DTO; never {@code null}
     * @throws FoodWiseException with {@link FoodWiseErrorCode#SERVICE_UNAVAILABLE} when
     *                           store-service returns an empty body
     */
    @CircuitBreaker(name = "storeServiceCircuitBreaker", fallbackMethod = "getMenuItemFallback")
    public InternalMenuItemDto getMenuItem(String itemId) {
        InternalMenuItemDto item = storeRestClient.get()
                .uri("/internal/items/{itemId}", itemId)
                .retrieve()
                .body(InternalMenuItemDto.class);
        if (item == null) {
            throw FoodWiseException.errorWithDescription(
                    FoodWiseErrorCode.SERVICE_UNAVAILABLE,
                    "Empty response from store-service for menu item: " + itemId);
        }
        return item;
    }

    /**
     * Fallback when store-service is unavailable.
     */
    @SuppressWarnings("unused")
    private InternalMenuItemDto getMenuItemFallback(String itemId, Throwable t) {
        log.error("Store service unavailable for item {}: {}", itemId, t.getMessage());
        throw FoodWiseException.errorWithDescription(
                FoodWiseErrorCode.SERVICE_UNAVAILABLE,
                "Store service is currently unavailable. Please try again later."
        );
    }
}
