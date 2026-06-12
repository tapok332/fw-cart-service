package kh.karazin.foodwise.cart.application.port.out;

import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;

/**
 * Outbound port for resolving authoritative catalog data from store-service.
 */
public interface StoreCatalogGateway {

    /**
     * Fetches the authoritative snapshot of a menu item.
     *
     * <p>Implementations must guarantee a complete snapshot or fail: an
     * unavailable store-service or an incomplete payload surfaces as the
     * service-level {@code SERVICE_UNAVAILABLE} error, never as a partially
     * populated snapshot.
     */
    MenuItemSnapshot getMenuItem(ItemId itemId);
}
