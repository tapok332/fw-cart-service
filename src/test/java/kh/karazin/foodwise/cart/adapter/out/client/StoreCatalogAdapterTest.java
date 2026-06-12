package kh.karazin.foodwise.cart.adapter.out.client;

import kh.karazin.foodwise.cart.domain.ItemId;
import kh.karazin.foodwise.cart.domain.MenuItemSnapshot;
import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
import kh.karazin.foodwise.common.exception.FoodWiseErrorCode;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.money.Money;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link StoreCatalogAdapter}: mapping of the internal DTO
 * into the domain {@link MenuItemSnapshot} and the incomplete-payload guard
 * (formerly asserted at the service layer — the guard moved into this
 * adapter with the hexagonal refactor, keeping the same error contract).
 */
@ExtendWith(MockitoExtension.class)
class StoreCatalogAdapterTest {

    private static final Currency UAH = Currency.getInstance("UAH");

    @Mock private StoreServiceClient storeServiceClient;

    @InjectMocks private StoreCatalogAdapter adapter;

    @Test
    @DisplayName("maps a complete internal DTO into a domain snapshot")
    void getMenuItem_mapsCompletePayloadToSnapshot() {
        ItemId itemId = new ItemId("menu-item-42");
        UUID storeId = UUID.randomUUID();
        when(storeServiceClient.getMenuItem("menu-item-42")).thenReturn(new InternalMenuItemDto(
                UUID.randomUUID(), "Espresso", Money.ofMajor(new BigDecimal("150"), UAH),
                "/images/espresso.png", storeId, Boolean.TRUE));

        MenuItemSnapshot snapshot = adapter.getMenuItem(itemId);

        assertThat(snapshot.itemId()).isEqualTo(itemId);
        assertThat(snapshot.name()).isEqualTo("Espresso");
        assertThat(snapshot.price()).isEqualTo(Money.ofMajor(new BigDecimal("150"), UAH));
        assertThat(snapshot.storeId().value()).isEqualTo(storeId);
        assertThat(snapshot.imageUrl()).isEqualTo("/images/espresso.png");
    }

    @Test
    @DisplayName("rejects a menu item with no storeId (data corruption guard)")
    void getMenuItem_throwsWhenPayloadMissingStoreId() {
        when(storeServiceClient.getMenuItem("menu-item-43")).thenReturn(new InternalMenuItemDto(
                UUID.randomUUID(), "Latte", Money.ofMajor(new BigDecimal("90"), UAH),
                null, /* storeId = */ null, Boolean.TRUE));

        assertThatThrownBy(() -> adapter.getMenuItem(new ItemId("menu-item-43")))
                .isInstanceOf(FoodWiseException.class)
                .extracting(e -> ((FoodWiseException) e).getErrorDetails().message())
                .isEqualTo(FoodWiseErrorCode.SERVICE_UNAVAILABLE.getMessage());
    }
}
