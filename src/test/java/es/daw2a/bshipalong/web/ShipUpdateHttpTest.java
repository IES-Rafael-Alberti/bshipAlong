package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.repository.AppRoleRepository;
import es.daw2a.bshipalong.repository.AppUserRepository;
import es.daw2a.bshipalong.repository.ShipRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ShipUpdateHttpTest {
    @Autowired MockMvc mvc;
    @Autowired es.daw2a.bshipalong.security.AccessTokenService tokens;
    @Autowired ShipRepository ships;
    @Autowired AppUserRepository users;
    @Autowired AppRoleRepository roles;
    @Autowired PasswordEncoder encoder;

    // Fixture: el token solo vale con una cuenta persistida, válida y con hash.
    private String token(String... roleNames) throws Exception {
        TestAccounts.ensureAccount(users, roles, encoder, "regression", roleNames);
        return tokens.issue("regression");
    }

    private String create() throws Exception {
        return mvc.perform(post("/api/games").header("Authorization", "Bearer " + token()).contentType("application/json")
                        .content("{\"boardSize\":8}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
    }

    private void place(String game, String name, int length, int x, int y, boolean horizontal)
            throws Exception {
        mvc.perform(post(game + "/ships").header("Authorization", "Bearer " + token()).contentType("application/json").content("""
                        {"shipName":"%s","length":%d,"startX":%d,"startY":%d,"isHorizontal":%s}
                        """.formatted(name, length, x, y, horizontal)))
                .andExpect(status().isCreated());
    }

    private void joinOpponentAndPlaceShip(String game) throws Exception {
        TestAccounts.ensureAccount(users, roles, encoder, "regression-opponent");
        String opponent = tokens.issue("regression-opponent");
        mvc.perform(post(game + "/join").header("Authorization", "Bearer " + opponent))
                .andExpect(status().isOk());
        mvc.perform(post(game + "/ships").header("Authorization", "Bearer " + opponent)
                        .contentType("application/json").content("""
                        {"shipName":"Opponent","length":1,"startX":7,"startY":7,"isHorizontal":true}
                        """))
                .andExpect(status().isCreated());
    }

    private Long shipId(String game) {
        Long gameId = Long.parseLong(game.substring(game.lastIndexOf('/') + 1));
        return ships.findByGame_Id(gameId).getFirst().getId();
    }

    @Test void putAndPatchThroughHttp() throws Exception {
        String game = create();
        place(game, "A", 2, 0, 0, true);
        Long shipId = shipId(game);

        mvc.perform(put(game + "/ships/" + shipId).header("Authorization", "Bearer " + token()).contentType("application/json").content("""
                        {"shipName":"B","length":3,"startX":2,"startY":2,"isHorizontal":false}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ships[0].shipName").value("B"))
                .andExpect(jsonPath("$.ships[0].startY").value(2));

        mvc.perform(patch(game + "/ships/" + shipId).header("Authorization", "Bearer " + token()).contentType("application/json")
                        .content("{\"startY\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ships[0].startY").value(3))
                .andExpect(jsonPath("$.ships[0].shipName").value("B"));
    }

    @Test void editAfterAttackReturns409ThroughHttp() throws Exception {
        String game = create();
        place(game, "A", 2, 0, 0, true);
        place(game, "B", 1, 4, 4, false);
        joinOpponentAndPlaceShip(game);
        Long shipId = shipId(game);

        mvc.perform(post(game + "/attacks").header("Authorization", "Bearer " + token()).contentType("application/json")
                        .content("{\"x\":7,\"y\":7}"))
                .andExpect(status().isCreated());

        mvc.perform(put(game + "/ships/" + shipId).header("Authorization", "Bearer " + token()).contentType("application/json").content("""
                        {"shipName":"A","length":2,"startX":0,"startY":1,"isHorizontal":true}
                        """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"));
    }

    @Test void outOfRangePatchReturns400AndKeepsShip() throws Exception {
        String game = create();
        place(game, "A", 2, 0, 0, true);
        Long shipId = shipId(game);

        mvc.perform(patch(game + "/ships/" + shipId).header("Authorization", "Bearer " + token()).contentType("application/json")
                        .content("{\"shipName\":\"B\",\"startX\":4294967296}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get(game)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ships[0].shipName").value("A"))
                .andExpect(jsonPath("$.ships[0].startX").value(0));
    }
}
