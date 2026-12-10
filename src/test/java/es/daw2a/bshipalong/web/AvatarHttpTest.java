package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.repository.AppRoleRepository;
import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.security.AccessTokenService;
import es.daw2a.bshipalong.config.AvatarStorage;
import es.daw2a.bshipalong.config.StorageProperties;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"spring.datasource.url=jdbc:h2:mem:avatar-http;DB_CLOSE_DELAY=-1",
        "spring.profiles.active="})
@AutoConfigureMockMvc
@Transactional
class AvatarHttpTest {
    static final Path STORAGE;
    static {
        try { STORAGE = Files.createTempDirectory("avatar-test-"); }
        catch (Exception ex) { throw new ExceptionInInitializerError(ex); }
    }

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.avatars-path", () -> STORAGE.toString());
    }

    @AfterAll
    static void cleanup() throws Exception {
        try (var files = Files.walk(STORAGE)) {
            for (Path path : files.sorted(java.util.Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @Autowired AccessTokenService tokens;
    @Autowired DataSource dataSource;
    String alice;
    String bob;

    @BeforeEach
    void setup() {
        TestAccounts.ensureAccount(users, roles, encoder, "avatar-alice", "PLAYER");
        TestAccounts.ensureAccount(users, roles, encoder, "avatar-bob", "PLAYER");
        alice = "Bearer " + tokens.issue("avatar-alice");
        bob = "Bearer " + tokens.issue("avatar-bob");
    }

    byte[] image(int rgb, int width, int height) throws Exception {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, rgb);
        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }

    void upload(String token, byte[] bytes, int expected) throws Exception {
        var file = new MockMultipartFile("avatar", "../../ignored.png", "image/png", bytes);
        var result = mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/users/me/avatar")
                .file(file).header("Authorization", token)).andExpect(status().is(expected));
        if (expected == 413) result.andExpect(jsonPath("$.error").value("PAYLOAD_TOO_LARGE"));
    }

    byte[] avatar(String token) throws Exception {
        return mvc.perform(get("/api/users/me/avatar").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void genericAuthenticationIsolationReplacementAndRejectedUploads() throws Exception {
        mvc.perform(get("/api/users/me/avatar")).andExpect(status().isUnauthorized());
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/users/me/avatar")
                .file(new MockMultipartFile("avatar", new byte[]{1}))).andExpect(status().isUnauthorized());
        byte[] generic = avatar(alice);
        assertArrayEquals(generic, avatar(bob));
        upload(alice, image(0xff0000, 2, 2), 204);
        byte[] first = avatar(alice);
        assertFalse(java.util.Arrays.equals(generic, first));
        assertArrayEquals(generic, avatar(bob));
        upload(alice, new byte[]{1, 2, 3}, 415);
        assertArrayEquals(first, avatar(alice));
        upload(alice, new byte[1_000_001], 413);
        assertArrayEquals(first, avatar(alice));
        upload(alice, image(0, 2001, 2000), 413);
        assertArrayEquals(first, avatar(alice));
        upload(alice, image(0x00ff00, 2, 2), 204);
        assertFalse(java.util.Arrays.equals(first, avatar(alice)));
        assertArrayEquals(generic, avatar(bob));
        mvc.perform(get("/api/users").header("Authorization", alice)).andExpect(status().isForbidden());
    }

    @Test
    void newMemoryContextDoesNotReuseAvatarForSameUserId() throws Exception {
        var properties = new StorageProperties(STORAGE.toString());
        Path firstPath;
        try (var first = new AvatarStorage(properties, dataSource);
             var second = new AvatarStorage(properties, dataSource)) {
            firstPath = first.directory();
            assertNotEquals(firstPath, second.directory());
            var oldContext = new AvatarController(users, first);
            var newContext = new AvatarController(users, second);
            java.security.Principal principal = () -> "avatar-alice";
            byte[] generic = newContext.get(principal).getBody();
            oldContext.put(principal, new MockMultipartFile("avatar", "photo.png", "image/png",
                    image(0xff0000, 2, 2)));
            assertFalse(java.util.Arrays.equals(generic, oldContext.get(principal).getBody()));
            assertArrayEquals(generic, newContext.get(principal).getBody());
            // Cleanup must remove the link, never its target.
            Files.createSymbolicLink(firstPath.resolve("outside"), STORAGE);
        }
        assertFalse(Files.exists(firstPath));
        assertTrue(Files.isDirectory(STORAGE));
    }

    @Test
    void persistentDatabaseKeepsConfiguredDirectoryAcrossContexts() throws Exception {
        Path db = STORAGE.resolve("file-db");
        var persistent = new DriverManagerDataSource("jdbc:h2:file:" + db, "sa", "");
        var properties = new StorageProperties(STORAGE.resolve("persistent-avatars").toString());
        java.security.Principal principal = () -> "avatar-alice";
        byte[] uploaded;
        try (var first = new AvatarStorage(properties, persistent)) {
            var controller = new AvatarController(users, first);
            controller.put(principal, new MockMultipartFile("avatar", "photo.png", "image/png",
                    image(0x0000ff, 2, 2)));
            uploaded = controller.get(principal).getBody();
        }
        try (var second = new AvatarStorage(properties, persistent)) {
            assertEquals(Path.of(properties.avatarsPath()), second.directory());
            assertArrayEquals(uploaded, new AvatarController(users, second).get(principal).getBody());
        }
    }

    @Test
    void reusedDirectoryAndUserIdDoNotInheritAnUnregisteredAvatar() throws Exception {
        var persistent = new DriverManagerDataSource("jdbc:h2:file:" + STORAGE.resolve("reuse-db"), "sa", "");
        var properties = new StorageProperties(STORAGE.resolve("reuse-avatars").toString());
        java.security.Principal principal = () -> "avatar-alice";
        try (var storage = new AvatarStorage(properties, persistent)) {
            var controller = new AvatarController(users, storage);
            byte[] generic = controller.get(principal).getBody();
            controller.put(principal, new MockMultipartFile("avatar", "photo.png", "image/png",
                    image(0xff0000, 2, 2)));
            String oldKey = users.findByUsername("avatar-alice").orElseThrow().getAvatarPath();
            assertTrue(Files.exists(storage.directory().resolve(oldKey)));
            // Una cuenta recién creada, incluso con el mismo ID, empieza con la columna nula.
            var account = users.findByUsername("avatar-alice").orElseThrow();
            account.changeAvatarPath(null);
            users.saveAndFlush(account);
            assertArrayEquals(generic, controller.get(principal).getBody());
            assertTrue(Files.exists(storage.directory().resolve(oldKey)));
            account.changeAvatarPath("../outside.png");
            users.saveAndFlush(account);
            assertArrayEquals(generic, controller.get(principal).getBody());
        }
    }
}
