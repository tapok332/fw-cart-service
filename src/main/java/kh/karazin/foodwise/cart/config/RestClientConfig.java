package kh.karazin.foodwise.cart.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * RestClient configuration for inter-service communication.
 */
@Configuration
public class RestClientConfig {

    @Value("${services.store-service.url:http://store-service:8083}")
    private String storeServiceUrl;

    @Value("${internal.service.secret}")
    private String internalServiceSecret;

    @Bean
    public RestClient storeRestClient(RestClient.Builder builder) {
        // Clone the Spring auto-configured builder so the RestClient inherits the
        // application message converters — including the registered Money Jackson
        // module — which is required to deserialize Money's {"amount","currency"}
        // wire shape inside InternalMenuItemDto.
        return builder.clone()
                .baseUrl(storeServiceUrl)
                .defaultHeader("X-Internal-Token", internalServiceSecret)
                .build();
    }
}
