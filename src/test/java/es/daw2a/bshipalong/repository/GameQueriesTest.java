package es.daw2a.bshipalong.repository;

import es.daw2a.bshipalong.domain.Game;
import es.daw2a.bshipalong.domain.GameStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class GameQueriesTest {
    @Autowired GameRepository games;

    @Test
    void derivedQueryReturnsOnlyActiveGamesWithRequestedStatus() {
        Game pending = games.save(new Game(8));
        Game running = new Game(10);
        running.setStatus(GameStatus.IN_PROGRESS);
        games.save(running);
        Game cancelled = new Game(12);
        cancelled.cancel();
        games.save(cancelled);
        games.flush();

        assertThat(games.findByActiveTrueAndStatus(GameStatus.PENDING))
                .extracting(Game::getId)
                .containsExactly(pending.getId());
    }

    @Test
    void jpqlReturnsOnlyActiveGamesWithMinimumBoardSize() {
        games.save(new Game(8));
        Game large = games.save(new Game(12));
        Game cancelled = new Game(15);
        cancelled.cancel();
        games.save(cancelled);
        games.flush();

        assertThat(games.findActiveWithMinimumBoardSize(10))
                .extracting(Game::getId)
                .containsExactly(large.getId());
    }

    @Test
    void activeQueryExcludesCancelledGames() {
        Game active = games.save(new Game(8));
        Game cancelled = new Game(12);
        cancelled.cancel();
        games.save(cancelled);
        games.flush();

        assertThat(games.findByActiveTrue())
                .extracting(Game::getId)
                .contains(active.getId())
                .doesNotContain(cancelled.getId());
    }
}