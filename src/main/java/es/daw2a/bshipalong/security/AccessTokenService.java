package es.daw2a.bshipalong.security;

import javax.crypto.SecretKey;
import java.time.Instant;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

public class AccessTokenService {
    private static final String ISSUER = "bshipalong";
    private static final String AUDIENCE = "bshipalong-client";
    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;

    public AccessTokenService(SecretKey key) {
        if (key == null || key.getEncoded() == null || key.getEncoded().length < 32) {
            throw new IllegalArgumentException("JWT key must have at least 256 bits");
        }
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
    }

    public String issue(String username) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(ISSUER).subject(username)
                .audience(java.util.List.of(AUDIENCE))
                .issuedAt(now).expiresAt(now.plusSeconds(900)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public String verify(String token) {
        return decode(token).getSubject();
    }

    public Jwt decode(String token) {
        Jwt jwt = decoder.decode(token);
        if (jwt.getExpiresAt() == null || jwt.getSubject() == null
                || jwt.getSubject().isBlank() || jwt.getAudience() == null
                || !jwt.getAudience().contains(AUDIENCE)) {
            throw new JwtException("Invalid access token claims");
        }
        return jwt;
    }
}
