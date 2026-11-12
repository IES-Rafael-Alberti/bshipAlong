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
import es.daw2a.bshipalong.dto.CreateGameDTO;

import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GameController.class)
class GameControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GameService service;

    private GameResponseDTO pending(long id) {
        return new GameResponseDTO(id, 10, "PENDING", null, List.of(), List.of());
    }

    @Test
    void getsExistingGame() throws Exception {
        when(service.getGame(17L)).thenReturn(pending(17L));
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
    void rejectsGameWithoutBody() throws Exception {
        mvc.perform(post("/api/games").contentType("application/json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listsGames() throws Exception {
        when(service.listGames(null)).thenReturn(List.of(pending(1L)));
        mvc.perform(get("/api/games")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void filtersByStatus() throws Exception {
        when(service.listGames(GameStatus.IN_PROGRESS)).thenReturn(List.of());
        mvc.perform(get("/api/games").param("status", "IN_PROGRESS"))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void createAcceptsBoardSizeAndReturnsCreatedLocation() throws Exception {
        when(service.createGame(new CreateGameDTO(8))).thenReturn(
                new GameResponseDTO(17L, 8, "PENDING", null, List.of(), List.of()));

        mvc.perform(post("/api/games").contentType("application/json")
                        .content("{\"boardSize\":8}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/games/17"))
                .andExpect(jsonPath("$.boardSize").value(8));
    }
}