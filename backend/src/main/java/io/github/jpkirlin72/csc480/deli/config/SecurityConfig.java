package io.github.jpkirlin72.csc480.deli.config;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService users(JdbcClient db) {
        return username -> db.sql("select password_hash, role from staff_user where username = ? and active")
                .param(username)
                .query((row, n) -> User.withUsername(username).password(row.getString("password_hash"))
                        .roles(row.getString("role")).build())
                .optional().orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.spa())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/csrf", "/api/login", "/error").permitAll()
                        .requestMatchers("/api/users/**").hasRole("GENERAL_MANAGER")
                        .requestMatchers(HttpMethod.POST, "/api/items").hasRole("GENERAL_MANAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/items/**").hasRole("GENERAL_MANAGER")
                        .requestMatchers("/api/audits/**", "/api/shipments/**").hasAnyRole("SHIFT_MANAGER", "GENERAL_MANAGER")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, failure) ->
                        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED)))
                .requestCache(cache -> cache.disable())
                .formLogin(form -> form.loginProcessingUrl("/api/login")
                        .successHandler((req, res, user) -> res.setStatus(HttpServletResponse.SC_NO_CONTENT))
                        .failureHandler((req, res, failure) -> res.setStatus(
                                failure instanceof InternalAuthenticationServiceException
                                        ? HttpServletResponse.SC_SERVICE_UNAVAILABLE
                                        : HttpServletResponse.SC_UNAUTHORIZED)))
                .logout(logout -> logout.logoutUrl("/api/logout")
                        .logoutSuccessHandler((req, res, user) -> res.setStatus(HttpServletResponse.SC_NO_CONTENT)))
                .build();
    }
}
