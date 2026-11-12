package es.daw2a.bshipalong.web;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.repository.GameRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/games")
public class GameController {
    private final GameRepository repository;

    public GameController(GameRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/{id}")
    public ResponseEntity<Game> get(@PathVariable("id") Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<Game> create() {
        Game saved = repository.save(new Game());
        return ResponseEntity.created(URI.create("/api/games/" + saved.getId()))
                .body(saved);
    }

    @GetMapping
    public List<Game> list(@RequestParam(name = "status", required = false) GameStatus status) {
        List<Game> games = repository.findAll();
        if (status == null) return games;
        return games.stream().filter(game -> game.getStatus() == status).toList();
    }
}
