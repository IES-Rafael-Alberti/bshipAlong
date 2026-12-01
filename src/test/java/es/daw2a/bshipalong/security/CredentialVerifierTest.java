package es.daw2a.bshipalong.security;

import es.daw2a.bshipalong.domain.AppUser;
import es.daw2a.bshipalong.repository.AppUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CredentialVerifierTest {
    @Test
    void acceptsTheCorrectPasswordForAnExistingAccount() {
        var users = mock(AppUserRepository.class);
        var encoder = new BCryptPasswordEncoder();
        var user = new AppUser("demo");
        user.changePasswordHash(encoder.encode("example-password"));
        when(users.findByUsername("demo")).thenReturn(Optional.of(user));
        var verifier = new CredentialVerifier(users, encoder);

        assertThat(verifier.verify("demo", "example-password")).isTrue();
    }

    @Test
    void rejectsUnknownUserWrongPasswordAndLegacyAccount() {
        var users = mock(AppUserRepository.class);
        var encoder = new BCryptPasswordEncoder();
        var user = new AppUser("demo");
        user.changePasswordHash(encoder.encode("example-password"));
        when(users.findByUsername("demo")).thenReturn(Optional.of(user));
        when(users.findByUsername("legacy")).thenReturn(Optional.of(new AppUser("legacy")));
        when(users.findByUsername("missing")).thenReturn(Optional.empty());
        var verifier = new CredentialVerifier(users, encoder);

        assertThat(verifier.verify("demo", "wrong-password")).isFalse();
        assertThat(verifier.verify("legacy", "example-password")).isFalse();
        assertThat(verifier.verify("missing", "example-password")).isFalse();
    }
}
