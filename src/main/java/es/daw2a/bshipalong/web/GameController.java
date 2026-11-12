package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.GameResponseDTO;
import es.daw2a.bshipalong.service.GameService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import es.daw2a.bshipalong.dto.CreateGameDTO;
import es.daw2a.bshipalong.dto.PlaceShipDTO;
import es.daw2a.bshipalong.dto.AttackDTO;

import jakarta.validation.Valid;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/games")
public class GameController {
    private final GameService service;

    public GameController(GameService service) {
        this.service = service;
    }

    @GetMapping("/{id}")
    public ResponseEntity<GameResponseDTO> get(@PathVariable("id") Long id) {
            return ResponseEntity.ok(service.getGame(id));
    }

    @PostMapping
    public ResponseEntity<GameResponseDTO> create(@Valid @RequestBody CreateGameDTO dto) {
        return created(service.createGame(dto));
    }

    @GetMapping
    public List<GameResponseDTO> list(
            @RequestParam(name = "status", required = false) GameStatus status) {
        return service.listGames(status);
    }

    @PostMapping("/{id}/ships")
    public ResponseEntity<GameResponseDTO> place(@PathVariable("id") Long id,
                                                 @Valid @RequestBody PlaceShipDTO dto) {
        return created(service.placeShip(id, dto));
    }

    @PostMapping("/{id}/attacks")
    public ResponseEntity<GameResponseDTO> attack(@PathVariable("id") Long id,
                                                  @Valid @RequestBody AttackDTO dto) {
        return created(service.attack(id, dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable("id") Long id) {
        service.cancelGame(id);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<GameResponseDTO> created(GameResponseDTO game) {
        return ResponseEntity.created(URI.create("/api/games/" + game.id())).body(game);
    }

    @ExceptionHandler(GameNotFoundException.class)
    public ResponseEntity<Void> missing(GameNotFoundException ex) {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Void> badRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().build();
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Void> conflict(IllegalStateException ex) {
        return ResponseEntity.status(409).build();
    }
}
