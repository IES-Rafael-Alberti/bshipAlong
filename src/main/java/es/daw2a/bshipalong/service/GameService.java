package es.daw2a.bshipalong.service;

import es.daw2a.bshipalong.domain.Attack;
import es.daw2a.bshipalong.domain.Board;
import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import es.daw2a.bshipalong.domain.exceptions.GameNotFoundException;
import es.daw2a.bshipalong.dto.GameResponseDTO;
import es.daw2a.bshipalong.repository.AttackRepository;
import es.daw2a.bshipalong.repository.BoardRepository;
import es.daw2a.bshipalong.repository.GameRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import es.daw2a.bshipalong.dto.CreateGameDTO;
import es.daw2a.bshipalong.dto.AttackDTO;

import es.daw2a.bshipalong.domain.Ship;
import es.daw2a.bshipalong.dto.PlaceShipDTO;
import es.daw2a.bshipalong.repository.ShipRepository;

import java.util.List;

import es.daw2a.bshipalong.domain.exceptions.ShipNotFoundException;
import tools.jackson.databind.JsonNode;

import es.daw2a.bshipalong.dto.PageResponseDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

@Service
@Transactional
public class GameService {
    private final GameRepository repository;
    private final ShipRepository shipRepository;
    private final AttackRepository attackRepository;
    private final BoardRepository boardRepository;

    public GameService(GameRepository repository, ShipRepository shipRepository,
                       AttackRepository attackRepository, BoardRepository boardRepository) {
        this.repository = repository;
        this.shipRepository = shipRepository;
        this.attackRepository = attackRepository;
        this.boardRepository = boardRepository;
    }

    public GameResponseDTO createGame(CreateGameDTO dto) {
        Game game = repository.save(new Game(dto.boardSize()));
        // Cada partida creada desde ahora tiene su tablero desde el principio;
        // las partidas anteriores ya heredaron el suyo con V9.
        boardRepository.save(new Board(game));
        return toResponse(game);
    }

    // Tablero de la partida en el modelo heredado de V9: uno por partida.
    // Para partidas muy antiguas sin tablero, lo crea la primera vez que hace falta.
    private Board boardOf(Game game) {
        return boardRepository.findFirstByGame_Id(game.getId())
                .orElseGet(() -> {
                    Board board = new Board(game);
                    boardRepository.save(board);
                    return board;
                });
    }

    @Transactional(readOnly = true)
    public GameResponseDTO getGame(Long id) {
        return toResponse(findGame(id));
    }

    @Transactional(readOnly = true)
    public PageResponseDTO<GameResponseDTO> listGames(GameStatus status, int page, int size) {
        var pageable = PageRequest.of(page, size, Sort.by("id").ascending());
        Page<Game> games = status == null
                ? repository.findByActiveTrue(pageable)
                : repository.findByActiveTrueAndStatus(status, pageable);
        return new PageResponseDTO<>(
                games.map(this::toResponse).getContent(),
                games.getNumber(),
                games.getSize(),
                games.getTotalElements(),
                games.getTotalPages(),
                games.isFirst(),
                games.isLast());
    }

    public GameResponseDTO placeShip(Long id, PlaceShipDTO dto) {
        Game game = findGame(id);
        if (game.getStatus() == GameStatus.WON || game.getStatus() == GameStatus.CANCELLED) {
            throw new IllegalStateException("Cannot place ships on a finished or cancelled game");
        }

        validateShipConfiguration(game, null,
                                  dto.shipName(), dto.length(),
                                  dto.startX(), dto.startY(),
                                  dto.isHorizontal());

        Ship ship= Ship.builder()
                .game(game)
                .board(boardOf(game))
                .shipName(dto.shipName())
                .length(dto.length())
                .startX(dto.startX())
                .startY(dto.startY())
                .isHorizontal(dto.isHorizontal())
                .sunk(false)
                .build();
        game.addShip(ship);
        shipRepository.save(ship);

        if (game.getStatus() == GameStatus.PENDING) {
            game.setStatus(GameStatus.IN_PROGRESS);
            repository.save(game);
        }
        return toResponse(game);
    }

    public GameResponseDTO replaceShip(Long gameId, Long shipId, PlaceShipDTO dto) {
        Game game = findGame(gameId);
        Ship ship = findShip(gameId, shipId);
        ensureShipEditable(game);
        validateShipConfiguration(game, shipId, dto.shipName(), dto.length(),
                dto.startX(), dto.startY(), dto.isHorizontal());

        ship.setShipName(dto.shipName());
        ship.setLength(dto.length());
        ship.setStartX(dto.startX());
        ship.setStartY(dto.startY());
        ship.setHorizontal(dto.isHorizontal());
        shipRepository.save(ship);
        return toResponse(game);
    }

    public GameResponseDTO patchShip(Long gameId, Long shipId, JsonNode patch) {
        if (patch == null || !patch.isObject()) {
            throw new IllegalArgumentException("Patch body must be a JSON object");
        }
        Game game = findGame(gameId);
        Ship ship = findShip(gameId, shipId);
        ensureShipEditable(game);

        String name = ship.getShipName();
        int length = ship.getLength();
        int startX = ship.getStartX();
        int startY = ship.getStartY();
        boolean horizontal = ship.isHorizontal();
        boolean changed = false;

        for (var field : patch.properties()) {
            String key = field.getKey();
            JsonNode value = field.getValue();
            switch (key) {
                case "shipName" -> {
                    name = requireText(value, "shipName");
                    changed = true;
                }
                case "length" -> {
                    length = requireInt(value, "length");
                    changed = true;
                }
                case "startX" -> {
                    startX = requireInt(value, "startX");
                    changed = true;
                }
                case "startY" -> {
                    startY = requireInt(value, "startY");
                    changed = true;
                }
                case "isHorizontal" -> {
                    horizontal = requireBoolean(value, "isHorizontal");
                    changed = true;
                }
                default -> throw new IllegalArgumentException("Field not editable: " + key);
            }
        }
        if (!changed) {
            throw new IllegalArgumentException("No editable fields provided");
        }

        validateShipConfiguration(game, shipId, name, length, startX, startY, horizontal);
        ship.setShipName(name);
        ship.setLength(length);
        ship.setStartX(startX);
        ship.setStartY(startY);
        ship.setHorizontal(horizontal);
        shipRepository.save(ship);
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
        attackRepository.save(Attack.builder().game(game)
                .board(boardOf(game))
                .x(dto.x()).y(dto.y()).hit(hit).build());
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


    private boolean occupies(Ship ship, int x, int y) {
        for (int i = 0; i < ship.getLength(); i++) {
            int sx = ship.getStartX() + (ship.isHorizontal() ? i : 0);
            int sy = ship.getStartY() + (ship.isHorizontal() ? 0 : i);
            if (sx == x && sy == y) return true;
        }
        return false;
    }

    private void validateShipConfiguration(Game game, Long excludeShipId,
                                           String name, int length, int startX,
                                           int startY, boolean horizontal) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Ship name is required");
        }
        if (length < 1) {
            throw new IllegalArgumentException("Ship length must be positive");
        }
        if (startX < 0 || startY < 0
                || startX >= game.getBoardSize() || startY >= game.getBoardSize()) {
            throw new IllegalArgumentException("Position out of bounds");
        }
        if (horizontal && (long) startX + length > game.getBoardSize()) {
            throw new IllegalArgumentException("Ship does not fit horizontally");
        }
        if (!horizontal && (long) startY + length > game.getBoardSize()) {
            throw new IllegalArgumentException("Ship does not fit vertically");
        }

        List<Ship> existing = shipRepository.findByGame_Id(game.getId());
        if (existing.stream()
                .filter(ship -> !isCurrent(ship, excludeShipId))
                .anyMatch(ship -> ship.getShipName().equals(name))) {
            throw new IllegalArgumentException("Ship name already used");
        }
        for (Ship other : existing) {
            if (isCurrent(other, excludeShipId)) {
                continue;
            }
            for (int i = 0; i < length; i++) {
                int x = startX + (horizontal ? i : 0);
                int y = startY + (horizontal ? 0 : i);
                if (occupies(other, x, y)) {
                    throw new IllegalArgumentException("Ships cannot overlap");
                }
            }
        }
    }

    private boolean isCurrent(Ship ship, Long excludeShipId) {
        return excludeShipId != null && excludeShipId.equals(ship.getId());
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

    private Ship findShip(Long gameId, Long shipId) {
        Ship ship = shipRepository.findById(shipId)
                .orElseThrow(() -> new ShipNotFoundException(shipId));
        if (!ship.getGame().getId().equals(gameId)) {
            throw new ShipNotFoundException(shipId);
        }
        return ship;
    }

    private void ensureShipEditable(Game game) {
        if (!game.isActive() || game.getStatus() == GameStatus.WON
                || game.getStatus() == GameStatus.CANCELLED) {
            throw new IllegalStateException("Cannot edit ships on a finished or cancelled game");
        }
        if (!attackRepository.findByGame_Id(game.getId()).isEmpty()) {
            throw new IllegalStateException("Cannot edit ships after the first attack");
        }
    }

    private String requireText(JsonNode value, String field) {
        if (value.isNull()) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        if (!value.isTextual()) {
            throw new IllegalArgumentException(field + " must be a string");
        }
        return value.asText();
    }

    private int requireInt(JsonNode value, String field) {
        if (value.isNull()) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        if (!value.isIntegralNumber()) {
            throw new IllegalArgumentException(field + " must be an integer");
        }
        if (!value.canConvertToInt()) {
            throw new IllegalArgumentException(field + " is outside the integer range");
        }
        return value.asInt();
    }

    private boolean requireBoolean(JsonNode value, String field) {
        if (value.isNull()) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        if (!value.isBoolean()) {
            throw new IllegalArgumentException(field + " must be a boolean");
        }
        return value.asBoolean();
    }
}