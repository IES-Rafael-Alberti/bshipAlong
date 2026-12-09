package es.daw2a.bshipalong.domain;

import jakarta.persistence.*;
import lombok.Getter;

@Entity
@Table(name = "board")
@Getter
public class Board {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // El tablero pertenece a una partida. En este corte cada partida existente
    // hereda un único tablero; varios tableros por partida llegan más adelante.
    // La migración V9 no inventa propietario ni rival: solo hereda la flota previa.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "game_id", nullable = false)
    private Game game;

    protected Board() {}
    public Board(Game game) {
        this.game = game;
    }
}
