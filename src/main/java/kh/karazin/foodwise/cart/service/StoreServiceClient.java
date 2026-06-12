package kh.karazin.foodwise.cart.service;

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
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoreServiceClient {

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
