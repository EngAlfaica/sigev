package mz.sigev.util;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import mz.sigev.domain.Venda;

/** Teste UNITARIO: logica pura, nao precisa de ecra nem de base de dados. */
class ComprovativoVendaTest {

    private Venda venda;

    @BeforeEach
    void preparar() {
        venda = new Venda();
        venda.adicionarItem(1L, "BEB001", "Agua mineral", new BigDecimal("35.00"), 3);    // 105.00
        venda.adicionarItem(2L, "MER001", "Arroz 5kg", new BigDecimal("450.50"), 2);      // 901.00
        venda.setId(12L);
        venda.setNumeroVenda("V000012");
        venda.setDataVenda(LocalDateTime.of(2026, 10, 28, 14, 35));
        venda.setTotal(venda.calcularTotal());                                            // 1006.00
    }

    @Test
    void cabecalhoTemONumeroADataOVendedorEOCliente() {
        String texto = ComprovativoVenda.gerar(venda, "Maria Vendedora", "Maria Santos");

        assertTrue(texto.contains("Venda:    V000012"));
        assertTrue(texto.contains("Data:     28/10/2026 14:35"));
        assertTrue(texto.contains("Vendedor: Maria Vendedora"));
        assertTrue(texto.contains("Cliente:  Maria Santos"));
    }

    @Test
    void semClienteMostraClienteOcasional() {
        assertTrue(ComprovativoVenda.gerar(venda, "Maria", null).contains("Cliente:  Cliente ocasional"));
        assertTrue(ComprovativoVenda.gerar(venda, "Maria", "   ").contains("Cliente:  Cliente ocasional"));
    }

    @Test
    void cadaItemTemNomeQuantidadePrecoESubtotal() {
        String texto = ComprovativoVenda.gerar(venda, "Maria", null);

        assertTrue(texto.contains("Agua mineral"));
        assertTrue(texto.contains("  3 x 35,00 MT"));
        assertTrue(texto.contains("105,00 MT"));
        assertTrue(texto.contains("Arroz 5kg"));
        assertTrue(texto.contains("  2 x 450,50 MT"));
        assertTrue(texto.contains("901,00 MT"));
    }

    @Test
    void totalAparecePorUltimoComOsMilharesSeparados() {
        String texto = ComprovativoVenda.gerar(venda, "Maria", null);

        String linhaTotal = texto.lines()
                .filter(linha -> linha.startsWith("TOTAL"))
                .findFirst().orElseThrow();
        assertTrue(linhaTotal.endsWith("1 006,00 MT"));
        assertEquals(ComprovativoVenda.LARGURA, linhaTotal.length());
    }

    @Test
    void todasAsLinhasComValoresTemExactamenteALarguraDoComprovativo() {
        String texto = ComprovativoVenda.gerar(venda, "Maria", null);

        // O valor fica sempre colado a margem direita: e isto que faz o alinhamento funcionar
        texto.lines()
                .filter(linha -> linha.endsWith(" MT"))
                .forEach(linha -> assertEquals(ComprovativoVenda.LARGURA, linha.length(), linha));
    }

    @Test
    void umNomeDeProdutoMuitoLongoECortadoParaNaoEstragarOAlinhamento() {
        Venda comNomeLongo = new Venda();
        comNomeLongo.adicionarItem(1L, "X1", "x".repeat(60), new BigDecimal("10.00"), 1);
        comNomeLongo.setId(1L);
        comNomeLongo.setNumeroVenda("V000001");
        comNomeLongo.setDataVenda(LocalDateTime.of(2026, 10, 28, 9, 0));
        comNomeLongo.setTotal(comNomeLongo.calcularTotal());

        String texto = ComprovativoVenda.gerar(comNomeLongo, "Maria", null);

        assertTrue(texto.lines().allMatch(linha -> linha.length() <= ComprovativoVenda.LARGURA));
    }
}