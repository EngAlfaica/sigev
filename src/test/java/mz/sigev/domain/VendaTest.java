package mz.sigev.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Teste UNITARIO do carrinho e dos calculos: logica pura, nao precisa de ecra nem de base de dados. */
class VendaTest {

    private Venda venda;

    @BeforeEach
    void preparar() {
        venda = new Venda();
    }

    private void adicionar(long produtoId, String preco, int quantidade) {
        venda.adicionarItem(produtoId, "COD" + produtoId, "Produto " + produtoId,
                new BigDecimal(preco), quantidade);
    }

    @Test
    void carrinhoNovoEstaVazioComTotalZero() {
        assertTrue(venda.estaVazio());
        assertEquals(new BigDecimal("0.00"), venda.calcularTotal());
    }

    @Test
    void subtotalEPrecoVezesQuantidade() {
        adicionar(1, "35.00", 3);

        assertEquals(new BigDecimal("105.00"), venda.getItens().get(0).getSubtotal());
    }

    @Test
    void totalSomaOsSubtotaisDeTodosOsItens() {
        adicionar(1, "35.00", 3);      // 105.00
        adicionar(2, "450.50", 2);     // 901.00

        assertEquals(new BigDecimal("1006.00"), venda.calcularTotal());
    }

    @Test
    void totalUsaAritmeticaDecimalExacta() {
        // Com double, 0.1 + 0.2 da 0.30000000000000004. Com BigDecimal da exactamente 0.30.
        adicionar(1, "0.10", 1);
        adicionar(2, "0.20", 1);
        assertEquals(new BigDecimal("0.30"), venda.calcularTotal());

        adicionar(3, "0.10", 3);       // 0.10 x 3 = 0.30
        assertEquals(new BigDecimal("0.60"), venda.calcularTotal());
    }

    @Test
    void adicionarOMesmoProdutoSomaAQuantidadeEmVezDeCriarOutraLinha() {
        adicionar(1, "35.00", 3);
        adicionar(1, "35.00", 2);

        assertEquals(1, venda.getItens().size());
        assertEquals(5, venda.getItens().get(0).getQuantidade());
        assertEquals(new BigDecimal("175.00"), venda.calcularTotal());
    }

    @Test
    void adicionarOMesmoProdutoComOutroPrecoERecusado() {
        adicionar(1, "35.00", 3);

        assertThrows(IllegalArgumentException.class, () -> adicionar(1, "40.00", 1));

        assertEquals(3, venda.getItens().get(0).getQuantidade());   // o carrinho ficou como estava
    }

    @Test
    void alterarQuantidadeMudaOSubtotalEOTotal() {
        adicionar(1, "35.00", 3);

        venda.alterarQuantidade(1L, 5);

        assertEquals(5, venda.getItens().get(0).getQuantidade());
        assertEquals(new BigDecimal("175.00"), venda.calcularTotal());
    }

    @Test
    void alterarQuantidadeDeProdutoForaDoCarrinhoERecusada() {
        adicionar(1, "35.00", 3);

        assertThrows(IllegalArgumentException.class, () -> venda.alterarQuantidade(99L, 1));
    }

    @Test
    void removerItemTiraOProdutoDoCarrinho() {
        adicionar(1, "35.00", 3);
        adicionar(2, "450.50", 2);

        assertTrue(venda.removerItem(1L));
        assertFalse(venda.removerItem(1L));        // ja nao la estava

        assertEquals(1, venda.getItens().size());
        assertEquals(new BigDecimal("901.00"), venda.calcularTotal());
    }

    @Test
    void rejeitaQuantidadesEPrecosInvalidos() {
        assertThrows(IllegalArgumentException.class, () -> adicionar(1, "35.00", 0));
        assertThrows(IllegalArgumentException.class, () -> adicionar(1, "35.00", -1));
        assertThrows(IllegalArgumentException.class, () -> adicionar(1, "0.00", 1));
        assertThrows(IllegalArgumentException.class, () -> adicionar(1, "-5.00", 1));
        assertThrows(IllegalArgumentException.class,
                () -> venda.adicionarItem(1L, "C", "N", null, 1));

        adicionar(2, "10.00", 1);
        assertThrows(IllegalArgumentException.class, () -> venda.alterarQuantidade(2L, 0));

        assertEquals(1, venda.getItens().size());   // so o item valido entrou
    }

    @Test
    void osItensNaoSaoModificaveisPorFora() {
        adicionar(1, "35.00", 3);

        assertThrows(UnsupportedOperationException.class,
                () -> venda.getItens().add(new ItemVenda()));
        assertThrows(UnsupportedOperationException.class,
                () -> venda.getItens().clear());
    }
}