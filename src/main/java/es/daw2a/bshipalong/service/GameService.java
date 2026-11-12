package es.daw2a.bshipalong.service;

import es.daw2a.bshipalong.domain.Attack;
import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.GameResponseDTO;
import es.daw2a.bshipalong.repository.AttackRepository;
import es.daw2a.bshipalong.repository.GameRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import es.daw2a.bshipalong.dto.CreateGameDTO;
import es.daw2a.bshipalong.dto.AttackDTO;

import es.daw2a.bshipalong.domain.Ship;
import es.daw2a.bshipalong.dto.PlaceShipDTO;
import es.daw2a.bshipalong.repository.ShipRepository;

import java.util.List;

@Service
@Transactional
public class GameService {
    private final GameRepository repository;
    private final ShipRepository shipRepository;
    private final AttackRepository attackRepository;

    public GameService(GameRepository repository, ShipRepository shipRepository, AttackRepository attackRepository) {
        this.repository = repository;
        this.shipRepository = shipRepository;
        this.attackRepository = attackRepository;
    }

    public GameResponseDTO createGame(CreateGameDTO dto) {
        return toResponse(repository.save(new Game(dto.boardSize())));
    }

    @Transactional(readOnly = true)
    public GameResponseDTO getGame(Long id) {
        return toResponse(findGame(id));
    }

    @Transactional(readOnly = true)
    public List<GameResponseDTO> listGames(GameStatus status) {
        return repository.findAll().stream().filter(Game::isActive)
                .filter(game -> status == null || game.getStatus() == status)
                .map(this::toResponse).toList();
    }

    public GameResponseDTO placeShip(Long id, PlaceShipDTO dto) {
        Game game = findGame(id);
        if (game.getStatus() == GameStatus.WON || game.getStatus() == GameStatus.CANCELLED) {
            throw new IllegalStateException("Cannot place ships on a finished or cancelled game");
        }
        validatePlacement(game, dto);
        validateNoOverlap(id, dto);

        Ship ship = Ship.builder().game(game).shipName(dto.shipName())
                .length(dto.length()).startX(dto.startX()).startY(dto.startY())
                .isHorizontal(dto.isHorizontal()).sunk(false).build();
        game.addShip(ship);
        shipRepository.save(ship);
        if (game.getStatus() == GameStatus.PENDING) {
            game.setStatus(GameStatus.IN_PROGRESS);
            repository.save(game);
        }
        return toResponse(game);
    }

    public GameResponseDTO attack(Long id, AttackDTO dto) {
        Game game = findGame(id);
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new IllegalStateException("Game is not in progress");
        }

        if(attackRepository.existsByGame_IdAndXAndY(id, dto.x(), dto.y())) {
            throw new IllegalArgumentException("Position already attacked");
        }

        List<Ship> ships = shipRepository.findByGame_Id(id);
        if(ships.isEmpty()) { throw new IllegalStateException("No ships placed yet");}
        boolean hit = ships.stream().anyMatch(s -> occupies(s, dto.x(), dto.y()));
        attackRepository.save(Attack.builder().game(game).x(dto.x()).y(dto.y()).hit(hit).build());
        checkSunkShips(game, ships);
        checkGameOver(game, ships);
        return toResponse(game);
    }

    public void cancelGame(Long id) {
        Game game = findGame(id);
        game.cancel();
        repository.save(game);
    }

    private void checkGameOver(Game game, List<Ship> ships) {
        if (!ships.isEmpty() && ships.stream().allMatch(Ship::isSunk)) {
            game.setStatus(GameStatus.WON);
            repository.save(game);
        }
    }

    private void checkSunkShips(Game game, List<Ship> ships) {
        var attacks = attackRepository.findByGame_Id(game.getId());
        for (Ship ship : ships) {
            boolean allHit = true;
            for (int i = 0; i < ship.getLength(); i++) {
                int x = ship.getStartX() + (ship.isHorizontal() ? i : 0);
                int y = ship.getStartY() + (ship.isHorizontal() ? 0 : i);
                if (attacks.stream().noneMatch(a -> a.getX() == x && a.getY() == y && a.isHit())) {
                    allHit = false;
                    break;
                }
            }
            if (allHit && !ship.isSunk()) {
                ship.setSunk(true);
                shipRepository.save(ship);
            }
        }
    }
    private void validatePlacement(Game game, PlaceShipDTO dto) {
        if (dto.startX() < 0 || dto.startY() < 0
                || dto.startX() >= game.getBoardSize() || dto.startY() >= game.getBoardSize()) {
            throw new IllegalArgumentException("Position out of bounds");
        }
        if (dto.isHorizontal() && (long) dto.startX() + dto.length() > game.getBoardSize()) {
            throw new IllegalArgumentException("Ship does not fit horizontally");
        }
        if (!dto.isHorizontal() && (long) dto.startY() + dto.length() > game.getBoardSize()) {
            throw new IllegalArgumentException("Ship does not fit vertically");
        }
        if (shipRepository.findByGame_Id(game.getId()).stream()
                .anyMatch(ship -> ship.getShipName().equals(dto.shipName()))) {
            throw new IllegalArgumentException("Ship name already used");
        }
    }

    private boolean occupies(Ship ship, int x, int y) {
        for (int i = 0; i < ship.getLength(); i++) {
            int sx = ship.getStartX() + (ship.isHorizontal() ? i : 0);
            int sy = ship.getStartY() + (ship.isHorizontal() ? 0 : i);
            if (sx == x && sy == y) return true;
        }
        return false;
    }

    private void validateNoOverlap(Long id, PlaceShipDTO dto) {
        for (Ship existing : shipRepository.findByGame_Id(id)) {
            for (int i = 0; i < dto.length(); i++) {
                int x = dto.startX() + (dto.isHorizontal() ? i : 0);
                int y = dto.startY() + (dto.isHorizontal() ? 0 : i);
                if (occupies(existing, x, y)) {
                    throw new IllegalArgumentException("Ships cannot overlap");
                }
            }
        }
    }

    private GameResponseDTO toResponse(Game game) {
        var ships = shipRepository.findByGame_Id(game.getId()).stream()
                .map(s -> new GameResponseDTO.ShipDTO(s.getId(), s.getShipName(),
                        s.getLength(), s.getStartX(), s.getStartY(), s.isHorizontal(), s.isSunk()))
                .toList();

        var attack = attackRepository.findByGame_Id(game.getId()).stream()
                .map(a -> new GameResponseDTO.AttackDTO(a.getId(),a.getX(), a.getY(), a.isHit(),a.getCreatedAt()))
                .toList();

        return new GameResponseDTO(game.getId(), game.getBoardSize(), game.getStatus().name(),
                game.getCreatedAt(), ships, attack);
    }



    private Game findGame(Long id) {
        return repository.findById(id).filter(Game::isActive)
                .orElseThrow(() -> new GameNotFoundException(id));
    }


}