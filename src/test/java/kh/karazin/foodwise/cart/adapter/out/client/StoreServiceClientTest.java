package kh.karazin.foodwise.cart.adapter.out.client;

import kh.karazin.foodwise.common.dto.internal.InternalMenuItemDto;
import kh.karazin.foodwise.common.exception.FoodWiseException;
import kh.karazin.foodwise.common.money.Money;
import kh.karazin.foodwise.common.money.MoneyJacksonModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Unit tests for {@link StoreServiceClient} verifying typed deserialization of
 * the store-service {@code /internal/items/{id}} response into
 * {@link InternalMenuItemDto}.
 */
class StoreServiceClientTest {

    private static final String BASE_URL = "http://store-service:8083";
    private static final Currency UAH = Currency.getInstance("UAH");

    private MockRestServiceServer mockServer;
    private StoreServiceClient client;

    @BeforeEach
    void setUp() {
        // The production RestClient inherits the Money Jackson module from the
        // auto-configured builder; replicate that here with an explicit Jackson 3
        // converter so the Money wire shape {"amount","currency"} deserializes.
        JsonMapper mapper = JsonMapper.builder().addModule(new MoneyJacksonModule()).build();
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(BASE_URL)
                .messageConverters(converters ->
                        converters.add(0, new JacksonJsonHttpMessageConverter(mapper)));
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();
        client = new StoreServiceClient(restClient);
    }

    @Test
    void getMenuItem_returnsTypedDto_whenSuccessfulResponse() {
        UUID itemId = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID storeId = UUID.fromString("22222222-2222-2222-2222-222222222222");
        // ADR 0010: internal endpoints return the DTO directly, no envelope.
        // price is Money on the wire: {"amount":"199.00","currency":"UAH"}.
        String body = """
                {
                  "id": "%s",
                  "name": "Margherita",
                  "price": {"amount": "199.00", "currency": "UAH"},
                  "imageUrl": "https://example.com/m.jpg",
                  "storeId": "%s",
                  "available": true
                }
                """.formatted(itemId, storeId);

        mockServer.expect(requestTo(BASE_URL + "/internal/items/" + itemId))
                .andExpect(method(org.springframework.http.HttpMethod.GET))
                .andRespond(withSuccess(body, org.springframework.http.MediaType.APPLICATION_JSON));

        InternalMenuItemDto dto = client.getMenuItem(itemId.toString());

        assertNotNull(dto);
        assertEquals(itemId, dto.id());
        assertEquals("Margherita", dto.name());
        // price deserializes into Money: 199.00 UAH == 19900 minor units
        assertEquals(Money.ofMajor(new BigDecimal("199.00"), UAH), dto.price());
        assertEquals("https://example.com/m.jpg", dto.imageUrl());
        assertEquals(storeId, dto.storeId());
        assertEquals(Boolean.TRUE, dto.available());
        mockServer.verify();
    }

    @Test
    void getMenuItem_throwsServiceUnavailable_whenBodyIsLiteralNull() {
        // Defensive: a literal-null body from store-service is treated as
        // SERVICE_UNAVAILABLE so the cart caller surfaces a clean 503
        // rather than NPE down the line.
        UUID itemId = UUID.fromString("33333333-3333-3333-3333-333333333333");

        mockServer.expect(requestTo(BASE_URL + "/internal/items/" + itemId))
                .andRespond(withSuccess("null", org.springframework.http.MediaType.APPLICATION_JSON));

        FoodWiseException ex = assertThrows(FoodWiseException.class,
                () -> client.getMenuItem(itemId.toString()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getErrorDetails().httpStatus());
        mockServer.verify();
    }
}
