package mz.sigev.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * O relatorio de vendas de um periodo: quantas vendas, quanto somam, o ticket medio e os produtos
 * mais vendidos. Objecto de LEITURA (um record), feito para mostrar e exportar.
 * Os dois extremos do periodo ({@code desde} e {@code ate}) sao INCLUSIVOS: contam os dois dias.
 *
 * @param apenasDoUtilizador true se so contam as vendas do utilizador com sessao (um vendedor)
 */
public record RelatorioVendas(LocalDate desde, LocalDate ate, long quantidade, BigDecimal total,
                              BigDecimal ticketMedio, List<ProdutoVendido> maisVendidos,
                              boolean apenasDoUtilizador) {

    public RelatorioVendas {
        maisVendidos = List.copyOf(maisVendidos);
    }
}