package com.wisefi.api.auth.security;

import java.util.List;
import java.util.Locale;

import com.wisefi.api.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
	@Bean
	AuthenticationManager passwordAuthenticationManager(UserRepository users, PasswordEncoder passwordEncoder) {
		var provider = new DaoAuthenticationProvider(email -> users.findByEmail(email)
				.filter(account -> "active".equals(account.getStatus()))
				.map(AccountPrincipal::new)
				.orElseThrow(() -> new UsernameNotFoundException("Active account not found")));
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

	@Bean
	SecurityFilterChain apiSecurity(HttpSecurity http,
			@Value("${wisefi.web.allowed-origin:}") String allowedOrigin) throws Exception {
		var cors = new UrlBasedCorsConfigurationSource();
		String origin = allowedOrigin.strip().replaceAll("/+$", "");
		if (!origin.isEmpty()) {
			if (origin.contains("*")) {
				throw new IllegalArgumentException("WISEFI_WEB_ORIGIN must be a specific web origin.");
			}
			var configuration = new CorsConfiguration();
			configuration.setAllowedOrigins(List.of(origin));
			configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
			configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT));
			configuration.setExposedHeaders(List.of("X-Listening-Plays-Remaining"));
			cors.registerCorsConfiguration("/api/**", configuration);
		}
		return http
				.cors(config -> config.configurationSource(cors))
				// API credentials are supplied exclusively through the Authorization header.
				.csrf(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(auth -> auth
						.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
						.requestMatchers("/api/auth/session/teacher").hasRole("TEACHER")
						.requestMatchers("/api/auth/session/student").hasRole("STUDENT")
						.requestMatchers("/api/teacher/**").hasRole("TEACHER")
						.requestMatchers("/api/student/assignments/*/listening", "/api/student/assignments/*/listening/**")
						.hasRole("STUDENT")
						.requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
						.anyRequest().authenticated())
				.oauth2ResourceServer(resource -> resource.jwt(jwt -> jwt.jwtAuthenticationConverter(token -> {
					String role = token.getClaimAsString("role");
					var authority = new SimpleGrantedAuthority("ROLE_" + role.toUpperCase(Locale.ROOT));
					return new JwtAuthenticationToken(token, List.of(authority));
				})))
				.build();
	}
}
