package es.daw2a.bshipalong.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest @AutoConfigureMockMvc @Transactional
class GameErrorsIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired es.daw2a.bshipalong.security.AccessTokenService tokens;

    @Test void expectedErrorsHaveSamePublicShape() throws Exception {
        String game = mvc.perform(post("/api/games").header("Authorization", "Bearer " + tokens.issue("regression")).contentType("application/json")
                        .content("{\"boardSize\":8}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getHeader("Location");
        mvc.perform(post(game + "/attacks").header("Authorization", "Bearer " + tokens.issue("regression")).contentType("application/json")
                        .content("{\"x\":0,\"y\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("CONFLICT"))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
        mvc.perform(post("/api/games").header("Authorization", "Bearer " + tokens.issue("regression")).contentType("application/json")
                        .content("{\"boardSize\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("VALIDATION_ERROR"));
        mvc.perform(delete(game).header("Authorization", "Bearer " + tokens.issue("regression"))).andExpect(status().isNoContent());
        mvc.perform(get(game)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }
}
