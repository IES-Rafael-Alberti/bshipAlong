package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.repository.GameRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GameController.class)
class GameControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GameRepository repository;

    private Game pendingGame(long id) {
        Game game = new Game();
        game.setId(id);
        return game;
    }

    @Test
    void getsExistingGame() throws Exception {
        when(repository.findById(17L)).thenReturn(Optional.of(pendingGame(17L)));

        mvc.perform(get("/api/games/17"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
    @Test
    void missingGameReturns404() throws Exception {
        when(repository.findById(999L)).thenReturn(Optional.empty());

        mvc.perform(get("/api/games/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }
    @Test
    void createsPendingGameWithLocation() throws Exception {
        when(repository.save(any(Game.class))).thenAnswer(invocation -> {
            Game game = invocation.getArgument(0);
            game.setId(99L);
            return game;
        });

        mvc.perform(post("/api/games"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/games/99"))
                .andExpect(jsonPath("$.id").value(99))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }
    @Test
    void listsGames() throws Exception {
        when(repository.findAll()).thenReturn(List.of(pendingGame(1L), pendingGame(2L)));

        mvc.perform(get("/api/games"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(1));
    }
    @Test
    void filtersByStatus() throws Exception {
        when(repository.findAll()).thenReturn(List.of(pendingGame(1L), pendingGame(2L)));

        mvc.perform(get("/api/games").param("status", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
