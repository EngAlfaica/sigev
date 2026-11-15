package mz.sigev.util;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.RelatorioVendas;
import mz.sigev.domain.VendaResumo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportadorCsvTest {

    private static VendaResumo venda(String vendedor, String cliente) {
        return new VendaResumo(1, "V-0001", LocalDateTime.of(2026, 11, 14, 10, 30),
                new BigDecimal("1250.5"), vendedor, cliente);
    }

    @Test
    void historicoSemVendasTemSoOCabecalho() {
        assertEquals("Numero;Data;Vendedor;Cliente;Total\r\n", ExportadorCsv.historicoComoCsv(List.of()));
    }

    @Test
    void historicoFormataDataEValorEClienteOcasional() {
        String csv = ExportadorCsv.historicoComoCsv(List.of(venda("Ana", null)));
        assertEquals("Numero;Data;Vendedor;Cliente;Total\r\n"
                + "V-0001;14/11/2026 10:30;Ana;Cliente ocasional;1250,50\r\n", csv);
    }

    @Test
    void textoComSeparadorEAspasFicaEntreAspas() {
        String csv = ExportadorCsv.historicoComoCsv(List.of(venda("Ana", "Joao; \"Jota\"")));
        assertEquals("Numero;Data;Vendedor;Cliente;Total\r\n"
                + "V-0001;14/11/2026 10:30;Ana;\"Joao; \"\"Jota\"\"\";1250,50\r\n", csv);
    }

    @Test
    void textoQueComecaPorFormulaFicaNeutralizado() {
        assertEquals("'=CMD()", ExportadorCsv.celula("=CMD()"));
        assertEquals("'+1", ExportadorCsv.celula("+1"));
        assertEquals("'@x", ExportadorCsv.celula("@x"));
        assertEquals("Ana", ExportadorCsv.celula("Ana"));
    }

    @Test
    void numeroTemDuasCasasEVirgula() {
        assertEquals("0,00", ExportadorCsv.numero(BigDecimal.ZERO));
        assertEquals("1500,00", ExportadorCsv.numero(new BigDecimal("1500")));
        assertEquals("0,13", ExportadorCsv.numero(new BigDecimal("0.125")));
    }

    @Test
    void relatorioTemResumoEProdutos() {
        RelatorioVendas relatorio = new RelatorioVendas(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 14),
                2, new BigDecimal("3000.00"), new BigDecimal("1500.00"),
                List.of(new ProdutoVendido(1, "P001", "Fogao", 3, new BigDecimal("2400.00"))), false);

        assertEquals("Relatorio de vendas\r\n"
                + "Periodo;01/11/2026 a 14/11/2026\r\n"
                + "Ambito;Todas as vendas\r\n"
                + "Numero de vendas;2\r\n"
                + "Total vendido;3000,00\r\n"
                + "Ticket medio;1500,00\r\n"
                + "\r\n"
                + "Posicao;Codigo;Produto;Unidades;Valor\r\n"
                + "1;P001;Fogao;3;2400,00\r\n", ExportadorCsv.relatorioComoCsv(relatorio));
    }

    @Test
    void ficheiroComecaPeloBomEEmUtf8(@TempDir Path pasta) throws IOException {
        Path destino = pasta.resolve("historico.csv");
        ExportadorCsv.exportarHistorico(destino, List.of(venda("Jo\u00e3o", null)));

        byte[] bytes = Files.readAllBytes(destino);
        assertEquals((byte) 0xEF, bytes[0]);
        assertEquals((byte) 0xBB, bytes[1]);
        assertEquals((byte) 0xBF, bytes[2]);
        String texto = new String(bytes, StandardCharsets.UTF_8);
        assertTrue(texto.contains("Jo\u00e3o"));
    }
}