package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.security.LoginService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AuthControllerTest {
    @Test
    void successfulLoginReturnsOnlyTheBearerToken() {
        var login = mock(LoginService.class);
        when(login.login("demo", "fictional-password")).thenReturn(Optional.of("signed-token"));
        var controller = new AuthController(login);

        var response = controller.login(new AuthController.LoginRequest("demo", "fictional-password"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(new AuthController.LoginResponse("signed-token", "Bearer"));
    }
}
