package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.repository.AppRoleRepository;
import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.security.AccessTokenService;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:avatar-real-http;DB_CLOSE_DELAY=-1")
class AvatarRealHttpTest {
    @Autowired Environment env;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @Autowired AccessTokenService tokens;
    @Autowired ObjectMapper mapper;

    @Test
    void bothSizeLimitsReturnSameErrorCode() throws Exception {
        TestAccounts.ensureAccount(users, roles, encoder, "avatar-real", "PLAYER");
        String token = tokens.issue("avatar-real");
        var client = HttpClient.newHttpClient();
        for (int size : new int[]{1_000_001, 1_200_000}) {
            var body = new ByteArrayOutputStream();
            body.write(("--fixture\r\nContent-Disposition: form-data; name=\"avatar\"; filename=\"x.png\"\r\n"
                    + "Content-Type: image/png\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            body.write(new byte[size]);
            body.write("\r\n--fixture--\r\n".getBytes(StandardCharsets.US_ASCII));
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"
                            + env.getProperty("local.server.port") + "/api/users/me/avatar"))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=fixture")
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(413, response.statusCode());
            assertEquals("PAYLOAD_TOO_LARGE", mapper.readTree(response.body()).get("error").asText());
        }
    }
}
