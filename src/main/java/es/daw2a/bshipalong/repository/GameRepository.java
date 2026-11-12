package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.Game;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, Long> {
}
