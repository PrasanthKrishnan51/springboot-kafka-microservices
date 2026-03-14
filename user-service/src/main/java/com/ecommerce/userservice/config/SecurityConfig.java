package com.ecommerce.userservice.config;

import com.ecommerce.userservice.filter.JwtAuthFilter;
import com.ecommerce.userservice.security.CustomUserDetailsService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
// CHANGED: @EnableGlobalMethodSecurity(prePostEnabled=true) → @EnableMethodSecurity
// prePostEnabled is true by default in Boot 3.x
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final CustomUserDetailsService userDetailsService;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        /*
         * CHANGED: Boot 3.x requires the new lambda DSL.
         * The old chained .and() style was deprecated in 5.7 and REMOVED in 6.x.
         *
         * OLD (2.7.x):
         *   http.csrf().disable()
         *       .authorizeRequests()
         *         .antMatchers("/api/v1/auth/**").permitAll()
         *         .anyRequest().authenticated()
         *       .and()
         *       .sessionManagement()
         *         .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
         *
         * NEW (3.x):
         *   http.csrf(AbstractHttpConfigurer::disable)
         *       .authorizeHttpRequests(auth -> auth
         *           .requestMatchers("/api/v1/auth/**").permitAll()
         *           .anyRequest().authenticated())
         *       .sessionManagement(session -> session
         *           .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
         *
         * KEY CHANGES:
         *   - authorizeRequests()    → authorizeHttpRequests()
         *   - antMatchers()          → requestMatchers()
         *   - .and() chaining        → lambda configurers
         *   - csrf().disable()       → csrf(AbstractHttpConfigurer::disable)
         */
        http
            .csrf(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/v1/auth/**").permitAll()
                .requestMatchers("/actuator/**").permitAll()
                .anyRequest().authenticated()
            )
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .authenticationProvider(authenticationProvider())
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
            throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}
