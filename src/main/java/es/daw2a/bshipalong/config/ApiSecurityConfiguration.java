package es.daw2a.bshipalong.config;

import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.security.AccessTokenService;
import es.daw2a.bshipalong.security.CredentialVerifier;
import es.daw2a.bshipalong.security.LoginService;
import java.util.Base64;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration(proxyBeanMethods = false)
public class ApiSecurityConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    CredentialVerifier credentialVerifier(AppUserRepository users, PasswordEncoder encoder) {
        return new CredentialVerifier(users, encoder);
    }

    @Bean
    AccessTokenService accessTokenService(@Value("${app.security.jwt.secret}") String secret) {
        byte[] decoded = Base64.getDecoder().decode(secret);
        return new AccessTokenService(new SecretKeySpec(decoded, "HmacSHA256"));
    }

    @Bean
    LoginService loginService(CredentialVerifier verifier, AccessTokenService tokens) {
        return new LoginService(verifier, tokens);
    }

    @Bean
    JwtDecoder jwtDecoder(AccessTokenService tokens) {
        return tokens::decode;
    }

    @Bean
    SecurityFilterChain apiFilterChain(HttpSecurity http) throws Exception {
        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/games", "/api/games/**").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(Customizer.withDefaults()))
                .build();
    }
}
