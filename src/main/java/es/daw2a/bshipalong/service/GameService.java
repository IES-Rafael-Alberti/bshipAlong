package es.daw2a.bshipalong.service;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.GameResponseDTO;
import es.daw2a.bshipalong.repository.GameRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class GameService {
    private final GameRepository repository;

    public GameService(GameRepository repository) {
        this.repository = repository;
    }

    public GameResponseDTO createGame() {
        return toResponse(repository.save(new Game()));
    }

    @Transactional(readOnly = true)
    public GameResponseDTO getGame(Long id) {
        return toResponse(repository.findById(id)
                .orElseThrow(() -> new GameNotFoundException(id)));
    }

    @Transactional(readOnly = true)
    public List<GameResponseDTO> listGames(GameStatus status) {
        return repository.findAll().stream()
                .filter(game -> status == null || game.getStatus() == status)
                .map(this::toResponse).toList();
    }

    private GameResponseDTO toResponse(Game game) {
        return new GameResponseDTO(game.getId(), game.getStatus().name());
    }
}
