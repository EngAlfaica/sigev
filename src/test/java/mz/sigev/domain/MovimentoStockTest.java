package mz.sigev.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MovimentoStockTest {

    private MovimentoStock movimento(int anterior, int posterior) {
        MovimentoStock m = new MovimentoStock();
        m.setStockAnterior(anterior);
        m.setStockPosterior(posterior);
        return m;
    }

    @Test
    void variacaoDeUmaSubidaEPositiva() {
        assertEquals(5, movimento(10, 15).variacao());
    }

    @Test
    void variacaoDeUmaDescidaENegativa() {
        assertEquals(-6, movimento(10, 4).variacao());
    }
}