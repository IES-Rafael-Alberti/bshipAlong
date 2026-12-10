package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;
import es.daw2a.bshipalong.security.AccessTokenService;
import es.daw2a.bshipalong.web.TestAccounts;
import org.springframework.security.crypto.password.PasswordEncoder;
import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres")
@Transactional
class PostgresVerificationIT {
    @Autowired JdbcTemplate jdbc;
    @Autowired GameRepository games;
    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired PasswordEncoder encoder;
    @Autowired AccessTokenService tokens;

    @Test
    void avatarEndpointStoresItsKeyInPostgres() throws Exception {
        TestAccounts.ensureAccount(users, roles, encoder, "pg-avatar", "PLAYER");
        String bearer = "Bearer " + tokens.issue("pg-avatar");
        byte[] generic = mvc.perform(get("/api/users/me/avatar").header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        var image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, 0xff0000);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/users/me/avatar")
                .file(new MockMultipartFile("avatar", "ignored.png", "image/png", bytes.toByteArray()))
                .header("Authorization", bearer)).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select avatar_path from app_user where username = ?",
                String.class, "pg-avatar")).matches("[0-9a-f-]{36}\\.png");
        byte[] actual = mvc.perform(get("/api/users/me/avatar").header("Authorization", bearer))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(actual).isNotEqualTo(generic);
    }

    @Test
    void migrationsAndQueriesWorkOnPostgres() {
        assertThat(jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success = true",
                Integer.class)).isEqualTo(12);
        Game pending = games.saveAndFlush(new Game(8));
        Game big = games.saveAndFlush(new Game(12));
        Game cancelled = new Game(15);
        cancelled.cancel();
        games.saveAndFlush(cancelled);

        assertThat(games.findByActiveTrueAndStatus(GameStatus.PENDING))
                .extracting(Game::getId).contains(pending.getId(), big.getId())
                .doesNotContain(cancelled.getId());
        assertThat(games.findActiveWithMinimumBoardSize(10))
                .extracting(Game::getId).contains(big.getId())
                .doesNotContain(pending.getId(), cancelled.getId());
    }
}
