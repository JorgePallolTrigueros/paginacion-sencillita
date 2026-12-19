package com.example.demopagination;

import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    @Bean
    @Profile("!mysql")
    UserDetailsService noAccounts() {
        return new InMemoryUserDetailsManager();
    }

    @Bean
    @Profile("mysql")
    UserDetailsService directoryReader(Environment env) {
        String username = env.getRequiredProperty("INDICE_USER");
        String password = env.getRequiredProperty("INDICE_PASSWORD");
        if (username.isBlank() || password.isBlank() || password.length() < 16) {
            throw new IllegalStateException("Define INDICE_USER e INDICE_PASSWORD de al menos 16 caracteres");
        }
        var encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        var user = User.withUsername(username).password(encoder.encode(password)).roles("READER").build();
        return new InMemoryUserDetailsManager(user);
    }

    @Bean
    SecurityFilterChain access(HttpSecurity http, Environment env) throws Exception {
        boolean privateMode = env.matchesProfiles("mysql");
        http.headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; "
                + "base-uri 'none'; form-action 'self'; frame-ancestors 'none'")));
        http.authorizeHttpRequests(auth -> {
            auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll();
            auth.requestMatchers(HttpMethod.GET, "/indice.css", "/indice.js", "/arte/*.svg",
                    "/favicon.svg", "/default-ui.css").permitAll();
            if (privateMode) {
                auth.requestMatchers(HttpMethod.GET, "/").hasRole("READER");
            } else {
                auth.requestMatchers(HttpMethod.GET, "/").permitAll();
            }
            auth.anyRequest().denyAll();
        });
        if (privateMode) {
            http.formLogin(login -> login.permitAll())
                    .logout(logout -> logout.logoutSuccessUrl("/login?logout").permitAll());
        }
        return http.build();
    }
}
