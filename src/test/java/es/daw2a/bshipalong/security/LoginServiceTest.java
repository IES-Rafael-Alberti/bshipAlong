package es.daw2a.bshipalong.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class LoginServiceTest {
    @Test
    void successfulLoginReturnsAnAccessToken() {
        var verifier = mock(CredentialVerifier.class);
        var tokens = mock(AccessTokenService.class);
        when(verifier.verify("demo", "example-password")).thenReturn(true);
        when(tokens.issue("demo")).thenReturn("signed-token");
        var service = new LoginService(verifier, tokens);
        assertThat(service.login("demo", "example-password")).contains("signed-token");
    }

    @Test
    void invalidCredentialsNeverIssueAToken() {
        var verifier = mock(CredentialVerifier.class);
        var tokens = mock(AccessTokenService.class);
        var service = new LoginService(verifier, tokens);
        assertThat(service.login("demo", "wrong-password")).isEmpty();
        verifyNoInteractions(tokens);
    }
}
