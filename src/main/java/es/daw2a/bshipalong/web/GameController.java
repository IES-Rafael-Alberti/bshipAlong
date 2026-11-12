package es.daw2a.bshipalong.web;


import es.daw2a.bshipalong.domain.GameStatus;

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
import tools.jackson.databind.JsonNode;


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


    @PutMapping("/{id}/ships/{shipId}")
    public ResponseEntity<GameResponseDTO> replaceShip(@PathVariable("id") Long id,
                                                       @PathVariable("shipId") Long shipId,
                                                       @Valid @RequestBody PlaceShipDTO dto) {
        return ResponseEntity.ok(service.replaceShip(id, shipId, dto));
    }

    @PatchMapping("/{id}/ships/{shipId}")
    public ResponseEntity<GameResponseDTO> patchShip(@PathVariable("id") Long id,
                                                     @PathVariable("shipId") Long shipId,
                                                     @RequestBody JsonNode patch) {
        return ResponseEntity.ok(service.patchShip(id, shipId, patch));
    }

    private ResponseEntity<GameResponseDTO> created(GameResponseDTO game) {
        return ResponseEntity.created(URI.create("/api/games/" + game.id())).body(game);
    }

}
