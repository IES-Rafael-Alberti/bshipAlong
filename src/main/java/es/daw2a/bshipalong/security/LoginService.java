package es.daw2a.bshipalong.security;

import java.util.Optional;

public class LoginService {
    private final CredentialVerifier verifier;
    private final AccessTokenService tokens;

    public LoginService(CredentialVerifier verifier, AccessTokenService tokens) {
        this.verifier = verifier;
        this.tokens = tokens;
    }

    public Optional<String> login(String username, String password) {
        return verifier.verify(username, password)
                ? Optional.of(tokens.issue(username)) : Optional.empty();
    }
}
