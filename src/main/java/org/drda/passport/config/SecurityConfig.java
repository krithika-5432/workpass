package org.drda.passport.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

/**
 * The first gate: which roles may open which addresses.
 * AccessPolicy is the second gate: whether this user may see this record.
 * CORS is not set up, so browsers refuse requests from other websites' scripts.
 */
@Configuration
public class SecurityConfig {

    private static final String CONTENT_POLICY = "default-src 'self'; img-src 'self' data:; "
            + "object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'";

    @Bean
    SecurityFilterChain pages(HttpSecurity http) throws Exception {
        return http
                .authorizeHttpRequests(allow -> allow
                        .requestMatchers("/", "/scoring-method", "/help", "/about", "/login", "/error",
                                "/style-guide", "/css/**", "/js/**", "/fonts/**", "/img/**",
                                "/vendor/**").permitAll()
                        .requestMatchers("/admin/**", "/contractors/new", "/contractors/*/edit",
                                "/works/new", "/works/*/edit").hasRole("ADMIN")
                        .requestMatchers("/contractors", "/contractors/compare", "/summaries/**", "/analytics")
                                .hasAnyRole("ADMIN", "REVIEWING_OFFICER", "DECISION_OFFICER")
                        // An alert is reviewed by an official who works with records. An admin can only read it.
                        .requestMatchers("/alerts/review").hasAnyRole("REVIEWING_OFFICER", "DECISION_OFFICER")
                        .requestMatchers("/alerts")
                                .hasAnyRole("ADMIN", "REVIEWING_OFFICER", "DECISION_OFFICER")
                        .requestMatchers("/contractors/*", "/contractors/*/score", "/contractors/*/card",
                                "/contractors/*/qr.svg", "/p/*")
                                .hasAnyRole("ADMIN", "REVIEWING_OFFICER", "DECISION_OFFICER", "CONTRACTOR")
                        .requestMatchers("/works/*/progress/**", "/works/*/reports/**", "/reports/*/edit",
                                "/ai/**").hasRole("FIELD_ENGINEER")
                        .requestMatchers("/verification/**").hasRole("REVIEWING_OFFICER")
                        .requestMatchers("/reports/*/dispute", "/reports/*/reply").hasRole("CONTRACTOR")
                        .requestMatchers("/disputes/*/start", "/disputes/*/accept", "/disputes/*/reject",
                                "/disputes/*/ask").hasRole("REVIEWING_OFFICER")
                        .requestMatchers("/disputes/**")
                                .hasAnyRole("REVIEWING_OFFICER", "CONTRACTOR", "FIELD_ENGINEER")
                        .anyRequest().authenticated())
                .formLogin(login -> login
                        .loginPage("/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/dashboard")
                        .failureUrl("/login?error"))
                .requestCache(cache -> cache.requestCache(returnToScannedCode()))
                .logout(logout -> logout.logoutSuccessUrl("/login?signedout"))
                .headers(headers -> headers
                        .contentSecurityPolicy(policy -> policy.policyDirectives(CONTENT_POLICY))
                        .referrerPolicy(policy -> policy.policy(ReferrerPolicy.SAME_ORIGIN))
                        .permissionsPolicyHeader(policy ->
                                policy.policy("camera=(), microphone=(), geolocation=()"))
                        .frameOptions(frame -> frame.deny()))
                .csrf(Customizer.withDefaults())
                .addFilterBefore(new RateLimitFilter(), UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    /** After sign-in everyone starts at the dashboard, except someone who scanned a QR code. */
    private static RequestCache returnToScannedCode() {
        HttpSessionRequestCache cache = new HttpSessionRequestCache();
        cache.setRequestMatcher(PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.GET, "/p/*"));
        return cache;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
