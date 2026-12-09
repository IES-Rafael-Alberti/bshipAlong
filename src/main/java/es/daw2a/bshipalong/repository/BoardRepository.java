package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.Board;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BoardRepository extends JpaRepository<Board, Long> {
    // En este corte cada partida tiene un único tablero heredado.
    Optional<Board> findFirstByGame_Id(Long gameId);
}
