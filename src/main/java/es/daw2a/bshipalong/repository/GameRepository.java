package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface GameRepository extends JpaRepository<Game, Long> {
    List<Game> findByActiveTrueAndStatus(GameStatus status);

    @Query("select g from Game g where g.active = true and g.boardSize >= :minSize")
    List<Game> findActiveWithMinimumBoardSize(@Param("minSize") int minSize);

    List<Game> findByActiveTrue();
    List<Game> findByActiveTrue(Sort sort);

    Page<Game> findByActiveTrue(Pageable pageable);
    Page<Game> findByActiveTrueAndStatus(GameStatus status, Pageable pageable);
}