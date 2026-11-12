package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.GameResponseDTO;
import es.daw2a.bshipalong.service.GameService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GameController.class)
class GameControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GameService service;

    @Test
    void getsExistingGame() throws Exception {
        when(service.getGame(17L)).thenReturn(new GameResponseDTO(17L, "PENDING"));
        mvc.perform(get("/api/games/17")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(17))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void missingGameReturns404() throws Exception {
        when(service.getGame(999L)).thenThrow(new GameNotFoundException(999L));
        mvc.perform(get("/api/games/999")).andExpect(status().isNotFound())
                .andExpect(content().string(""));
    }

    @Test
    void createsPendingGameWithLocation() throws Exception {
        when(service.createGame()).thenReturn(new GameResponseDTO(99L, "PENDING"));
        mvc.perform(post("/api/games")).andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/games/99"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void listsGames() throws Exception {
        when(service.listGames(null)).thenReturn(List.of(new GameResponseDTO(1L, "PENDING")));
        mvc.perform(get("/api/games")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void filtersByStatus() throws Exception {
        when(service.listGames(GameStatus.IN_PROGRESS)).thenReturn(List.of());
        mvc.perform(get("/api/games").param("status", "IN_PROGRESS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }
}
