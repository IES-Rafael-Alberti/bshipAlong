package es.daw2a.bshipalong.security;

import es.daw2a.bshipalong.repository.AppUserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

public class CredentialVerifier {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public CredentialVerifier(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
        this.dummyHash = encoder.encode("non-login-dummy-value");
    }

    public boolean verify(String username, String password) {
        var user = users.findByUsername(username);
        String storedHash = user.map(account -> account.getPasswordHash()).orElse(null);
        boolean matches = encoder.matches(password, storedHash == null ? dummyHash : storedHash);
        return storedHash != null && matches;
    }
}
