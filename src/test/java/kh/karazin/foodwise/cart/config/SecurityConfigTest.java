package kh.karazin.foodwise.cart.config;

import kh.karazin.foodwise.cart.adapter.in.rest.AddToCartRequest;
import kh.karazin.foodwise.cart.adapter.in.rest.CartController;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test for security wiring in fw-cart-service.
 *
 * <p>Asserts that the security configuration is present, that
 * {@link EnableMethodSecurity} is active, and that all cart endpoints
 * carry {@link PreAuthorize} annotations requiring an authenticated principal.
 *
 * <p>Why metadata-only:
 * <ul>
 *   <li>{@code @WebMvcTest} drags in Spring Boot 4 servlet auto-configuration
 *       which conflicts with transitive {@code @PersistenceContext} usage in
 *       the scanned components.</li>
 *   <li>The risk we're protecting against is regressions where someone removes
 *       {@code @PreAuthorize} or {@code @EnableMethodSecurity}. Reflection
 *       catches that without spinning up a context.</li>
 * </ul>
 *
 * <p>End-to-end verification (gateway-injected X-User-Id reaches the controller
 * and unauthenticated requests are rejected) is covered by manual smoke tests.
 */
class SecurityConfigTest {

    @Test
    void securityConfig_hasEnableMethodSecurity() {
        assertThat(SecurityConfig.class.isAnnotationPresent(EnableMethodSecurity.class))
                .as("SecurityConfig must enable @PreAuthorize via @EnableMethodSecurity")
                .isTrue();
    }

    @Test
    void cartEndpoints_requireAuthenticatedUser() throws NoSuchMethodException {
        assertRequiresAuthenticated(CartController.class.getDeclaredMethod(
                "getCart", String.class));
        assertRequiresAuthenticated(CartController.class.getDeclaredMethod(
                "addToCart", String.class, AddToCartRequest.class));
        assertRequiresAuthenticated(CartController.class.getDeclaredMethod(
                "updateQuantity", String.class, String.class, int.class));
        assertRequiresAuthenticated(CartController.class.getDeclaredMethod(
                "removeFromCart", String.class, String.class));
        assertRequiresAuthenticated(CartController.class.getDeclaredMethod(
                "clearCart", String.class));
    }

    private static void assertRequiresAuthenticated(Method method) {
        PreAuthorize annotation = method.getAnnotation(PreAuthorize.class);
        assertThat(annotation)
                .as("%s must be annotated with @PreAuthorize",
                        method.getDeclaringClass().getSimpleName() + "#" + method.getName())
                .isNotNull();
        assertThat(annotation.value())
                .as("%s must require an authenticated principal",
                        method.getDeclaringClass().getSimpleName() + "#" + method.getName())
                .contains("isAuthenticated()");
    }
}
