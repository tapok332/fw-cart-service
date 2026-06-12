package kh.karazin.foodwise.cart.config;

import kh.karazin.foodwise.common.security.InternalAuthFilter;
import kh.karazin.foodwise.common.security.XUserHeadersAuthFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Security configuration for fw-cart-service.
 *
 * <h3>Filter chain</h3>
 * <ol>
 *   <li>{@link InternalAuthFilter} — gates every non-{@code /actuator/health} request
 *       behind a shared {@code X-Internal-Token} header. Direct external access
 *       (bypassing the gateway) is rejected with HTTP 403.</li>
 *   <li>{@link XUserHeadersAuthFilter} — reads gateway-injected
 *       {@code X-User-Id} / {@code X-User-Roles} headers and populates the
 *       Spring SecurityContext so that {@code @PreAuthorize} expressions work.
 *       Skips {@code /internal/**} and {@code /actuator/**}.</li>
 * </ol>
 *
 * <p>Replaces the previous bespoke {@code FilterRegistrationBean} setup
 * (custom X-User-Id check) with the project-wide shared filter from fw-common.
 * Endpoint-level checks now go through {@code @PreAuthorize} (enabled by
 * {@link EnableMethodSecurity}) rather than path-prefix string matching.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public XUserHeadersAuthFilter xUserHeadersAuthFilter() {
        return new XUserHeadersAuthFilter();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           XUserHeadersAuthFilter xUserHeadersAuthFilter,
                                           @Value("${internal.service.secret}") String internalSecret) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .addFilterBefore(new InternalAuthFilter(internalSecret), UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(xUserHeadersAuthFilter, InternalAuthFilter.class)
                .build();
    }
}
