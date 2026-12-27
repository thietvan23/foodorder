package com.haui.FoodApp.config;

import com.haui.FoodApp.exception.CustomAccessDeniedHandler;
import com.haui.FoodApp.exception.JwtAuthenticationEntryPoint;
import com.haui.FoodApp.auth_users.controller.GoogleOAuth2FailureHandler;
import com.haui.FoodApp.auth_users.controller.GoogleOAuth2SuccessHandler;
import com.haui.FoodApp.auth_users.service.GoogleOidcUserService;
import com.haui.FoodApp.security.CustomUserDetailsService;
import com.haui.FoodApp.security.JwtAuthenticationFilter;
import com.haui.FoodApp.security.JwtService;

import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.Arrays;
import java.util.List;

import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

@Configuration
@EnableMethodSecurity
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class SecurityConfig {

    @Bean
    BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService users, BCryptPasswordEncoder encoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(encoder);
        return provider;
    }

    @Bean
    AuthenticationManager authenticationManager(DaoAuthenticationProvider provider) {
        return new ProviderManager(provider);
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${app.cors.allowed-origins:}") String origins) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(Arrays.stream(origins.split(",")).map(String::trim)
                .filter(origin -> !origin.isEmpty()).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
            JwtService jwt, CustomUserDetailsService users, JwtAuthenticationEntryPoint entryPoint,
            CustomAccessDeniedHandler deniedHandler, CorsConfigurationSource corsConfigurationSource,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver,
            ObjectProvider<ClientRegistrationRepository> registrationRepository,
            ObjectProvider<GoogleOidcUserService> googleOidcUserService,
            ObjectProvider<GoogleOAuth2SuccessHandler> googleSuccessHandler,
            ObjectProvider<GoogleOAuth2FailureHandler> googleFailureHandler) throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwt, users, entryPoint, resolver);
        HttpSecurity configured = http
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint).accessDeniedHandler(deniedHandler))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers(GET, "/", "/index.html", "/shop/**").permitAll()
                        .requestMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
                        .requestMatchers(POST, "/api/auth/register", "/api/auth/login").permitAll()
                        .requestMatchers(POST, "/api/auth/google/exchange").permitAll()
                        .requestMatchers(GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs",
                                "/v3/api-docs/**", "/v3/api-docs.yaml").permitAll()
                        .requestMatchers(GET, "/api/menu/**", "/api/categories/**", "/api/reviews/**").permitAll()
                        .requestMatchers(POST, "/api/menu/recommendations").authenticated()
                        .requestMatchers(POST, "/api/reviews/**").authenticated()
                        .requestMatchers(GET, "/api/users/account").authenticated()
                        .requestMatchers(PUT, "/api/users/update").authenticated()
                        .requestMatchers(DELETE, "/api/users/deactivate").authenticated()
                        .requestMatchers("/api/cart/**").authenticated()
                        .requestMatchers("/api/users/**", "/api/roles/**", "/api/menu/**",
                                "/api/categories/**", "/api/reviews/**", "/api/admin/**").hasAuthority("ADMIN")
                        .requestMatchers(GET, "/api/orders/all", "/api/orders/unique-customers",
                                "/api/payment/all", "/api/payments/all").hasAuthority("ADMIN")
                        .requestMatchers(PUT, "/api/orders/update").hasAuthority("ADMIN")
                        .requestMatchers(POST, "/api/orders/checkout").hasAuthority("USER")
                        .requestMatchers(GET, "/api/orders/my-orders", "/api/payment/{id:[0-9]+}", "/api/orders/{id:[0-9]+}",
                                "/api/orders/order-item/{id:[0-9]+}").authenticated()
                        .requestMatchers(POST, "/api/payment/mock").authenticated()
                        .anyRequest().denyAll())
                .addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class);
        ClientRegistrationRepository registrations = registrationRepository.getIfAvailable();
        if (registrations != null) {
            configured.oauth2Login(oauth2 -> oauth2
                    .clientRegistrationRepository(registrations)
                    .userInfoEndpoint(userInfo -> userInfo.oidcUserService(googleOidcUserService.getObject()))
                    .successHandler(googleSuccessHandler.getObject())
                    .failureHandler(googleFailureHandler.getObject()));
        }
        return configured.build();
    }
}
