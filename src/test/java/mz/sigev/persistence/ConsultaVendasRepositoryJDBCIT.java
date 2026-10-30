package mz.sigev.persistence;

import mz.sigev.config.ConnectionFactory;
import mz.sigev.domain.Categoria;
import mz.sigev.domain.Cliente;
import mz.sigev.domain.Perfil;
import mz.sigev.domain.Produto;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.Utilizador;
import mz.sigev.domain.Venda;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;
import mz.sigev.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ConsultaVendasRepositoryJDBCIT {

    private ConnectionFactory fabrica;
    private ConsultaVendasRepository consultas;
    private VendaRepository vendas;
    private Long agua;
    private Long maria;          // utilizadora "Maria Vendedora"
    private Long joao;           // utilizador "Joao Vendedor"
    private Long cliente;        // cliente "Cliente Teste"

    @BeforeEach
    void preparar() throws SQLException {
        fabrica = BaseDadosTeste.fabrica();
        BaseDadosTeste.limpar(fabrica);
        consultas = new ConsultaVendasRepositoryJDBC(fabrica);
        vendas = new VendaRepositoryJDBC(fabrica);

        Long categoriaId = new CategoriaRepositoryJDBC(fabrica)
                .inserir(new Categoria("Geral", null)).getId();
        Produto p = new Produto();
        p.setCodigo("BEB001");
        p.setNome("Agua mineral");
        p.setPrecoVenda(new BigDecimal("35.00"));
        p.setQuantidadeStock(10);
        p.setStockMinimo(2);
        p.setCategoriaId(categoriaId);
        agua = new ProdutoRepositoryJDBC(fabrica).inserir(p).getId();

        maria = novoUtilizador("maria", "Maria Vendedora");
        joao = novoUtilizador("joao", "Joao Vendedor");
        cliente = new ClienteRepositoryJDBC(fabrica).inserir(new Cliente("Cliente Teste", null, null)).getId();
    }

    // ---------------- apoio ----------------

    private Long novoUtilizador(String login, String nomeCompleto) {
        Utilizador u = new Utilizador();
        u.setNomeUtilizador(login);
        u.setNomeCompleto(nomeCompleto);
        u.setPalavraPasseHash("hash-de-teste");
        u.setPerfil(Perfil.VENDEDOR);
        return new UtilizadorRepositoryJDBC(fabrica).inserir(u).getId();
    }

    /** Regista uma venda REAL (de 1 agua, a 35.00), pela transaccao verdadeira. */
    private Venda vender(Long utilizadorId, Long clienteId) {
        Venda v = new Venda();
        v.setUtilizadorId(utilizadorId);
        v.setClienteId(clienteId);
        v.adicionarItem(agua, "BEB001", "Agua mineral", new BigDecimal("35.00"), 1);
        return vendas.registar(v);
    }

    /** O instante de uma venda vem da base de dados (agora): para testar periodos, fixa-se-lhe uma data. */
    private void definirData(Venda venda, String dataHora) throws SQLException {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE vendas SET data_venda = ? WHERE id = ?")) {
            ps.setTimestamp(1, Timestamp.valueOf(dataHora));          // formato "2026-10-01 23:59:59"
            ps.setLong(2, venda.getId());
            ps.executeUpdate();
        }
    }

    /** Ainda nao ha ecra para anular vendas: para testar o filtro, anula-se directamente na base de dados. */
    private void anular(Venda venda) throws SQLException {
        try (Connection con = fabrica.getConnection();
             PreparedStatement ps = con.prepareStatement("UPDATE vendas SET estado = 'ANULADA' WHERE id = ?")) {
            ps.setLong(1, venda.getId());
            ps.executeUpdate();
        }
    }

    // ---------------- resumir ----------------

    @Test
    void resumirContaESomaAsVendasDoPeriodo() {
        vender(maria, null);
        vender(joao, null);
        vender(maria, cliente);
        LocalDateTime agora = LocalDateTime.now();

        ResumoVendas resumo = consultas.resumir(agora.minusDays(1), agora.plusDays(1), null);

        assertEquals(3L, resumo.quantidade());
        assertEquals(0, new BigDecimal("105.00").compareTo(resumo.total()));     // 3 x 35.00
    }

    @Test
    void resumirSemVendasDevolveZeroComDuasCasasDecimais() {
        LocalDateTime agora = LocalDateTime.now();

        ResumoVendas resumo = consultas.resumir(agora.minusDays(1), agora.plusDays(1), null);

        assertEquals(0L, resumo.quantidade());
        assertEquals(new BigDecimal("0.00"), resumo.total());                   // 0.00, e nao 0 nem null
    }

    @Test
    void resumirComUtilizadorSoContaAsVendasDele() {
        vender(maria, null);
        vender(maria, null);
        vender(joao, null);
        LocalDateTime agora = LocalDateTime.now();

        ResumoVendas daMaria = consultas.resumir(agora.minusDays(1), agora.plusDays(1), maria);
        ResumoVendas doJoao = consultas.resumir(agora.minusDays(1), agora.plusDays(1), joao);

        assertEquals(2L, daMaria.quantidade());
        assertEquals(0, new BigDecimal("70.00").compareTo(daMaria.total()));
        assertEquals(1L, doJoao.quantidade());
        assertEquals(0, new BigDecimal("35.00").compareTo(doJoao.total()));
    }

    @Test
    void resumirIgnoraAsVendasAnuladas() throws SQLException {
        Venda concluida = vender(maria, null);
        Venda anulada = vender(maria, null);
        anular(anulada);
        LocalDateTime agora = LocalDateTime.now();

        ResumoVendas resumo = consultas.resumir(agora.minusDays(1), agora.plusDays(1), null);

        assertEquals(1L, resumo.quantidade());
        assertEquals(0, new BigDecimal("35.00").compareTo(resumo.total()));
    }

    @Test
    void oPeriodoIncluiOInicioEExcluiOFim() throws SQLException {
        Venda antesDaMeiaNoite = vender(maria, null);
        Venda naMeiaNoite = vender(maria, null);
        definirData(antesDaMeiaNoite, "2026-10-01 23:59:59");
        definirData(naMeiaNoite, "2026-10-02 00:00:00");

        // [02 00:00, 03 00:00): a venda da meia-noite exacta conta (o inicio e incluido)
        ResumoVendas dia2 = consultas.resumir(
                LocalDateTime.of(2026, 10, 2, 0, 0), LocalDateTime.of(2026, 10, 3, 0, 0), null);
        // [01 00:00, 02 00:00): a venda da meia-noite exacta ja NAO conta (o fim e excluido)
        ResumoVendas dia1 = consultas.resumir(
                LocalDateTime.of(2026, 10, 1, 0, 0), LocalDateTime.of(2026, 10, 2, 0, 0), null);
        ResumoVendas osDois = consultas.resumir(
                LocalDateTime.of(2026, 10, 1, 0, 0), LocalDateTime.of(2026, 10, 3, 0, 0), null);

        assertEquals(1L, dia2.quantidade());
        assertEquals(1L, dia1.quantidade());                    // so a das 23:59:59
        assertEquals(2L, osDois.quantidade());                  // nenhuma venda conta em dois dias, nenhuma se perde
    }

    // ---------------- listarRecentes ----------------

    @Test
    void listarRecentesOrdenaDaMaisRecenteELimitaOResultado() throws SQLException {
        Venda primeira = vender(maria, null);
        Venda segunda = vender(maria, null);
        Venda terceira = vender(maria, null);
        definirData(primeira, "2026-10-01 10:00:00");
        definirData(segunda, "2026-10-02 10:00:00");
        definirData(terceira, "2026-10-03 10:00:00");

        List<VendaResumo> recentes = consultas.listarRecentes(2, null);

        assertEquals(2, recentes.size());                       // so as 2 pedidas
        assertEquals(terceira.getNumeroVenda(), recentes.get(0).numeroVenda());    // a mais recente primeiro
        assertEquals(segunda.getNumeroVenda(), recentes.get(1).numeroVenda());
    }

    @Test
    void listarRecentesTrazOsNomesDoVendedorEDoCliente() throws SQLException {
        Venda comCliente = vender(maria, cliente);
        Venda semCliente = vender(joao, null);
        definirData(comCliente, "2026-10-01 10:00:00");
        definirData(semCliente, "2026-10-02 10:00:00");

        List<VendaResumo> recentes = consultas.listarRecentes(10, null);

        assertEquals(2, recentes.size());
        VendaResumo maisRecente = recentes.get(0);               // a do Joao, sem cliente
        assertEquals("Joao Vendedor", maisRecente.nomeVendedor());
        assertNull(maisRecente.nomeCliente());                   // o LEFT JOIN: a venda aparece mesmo sem cliente
        assertEquals("Cliente ocasional", maisRecente.clienteParaMostrar());
        VendaResumo maisAntiga = recentes.get(1);                // a da Maria, com cliente
        assertEquals("Maria Vendedora", maisAntiga.nomeVendedor());
        assertEquals("Cliente Teste", maisAntiga.nomeCliente());
        assertEquals(0, new BigDecimal("35.00").compareTo(maisAntiga.total()));
    }

    @Test
    void listarRecentesComUtilizadorSoTrazAsDele() {
        vender(maria, null);
        vender(maria, null);
        vender(joao, null);

        List<VendaResumo> daMaria = consultas.listarRecentes(10, maria);
        List<VendaResumo> doJoao = consultas.listarRecentes(10, joao);

        assertEquals(2, daMaria.size());
        daMaria.forEach(v -> assertEquals("Maria Vendedora", v.nomeVendedor()));
        assertEquals(1, doJoao.size());
        assertEquals("Joao Vendedor", doJoao.get(0).nomeVendedor());
    }

    @Test
    void listarRecentesIgnoraAsVendasAnuladas() throws SQLException {
        Venda concluida = vender(maria, null);
        Venda anulada = vender(maria, null);
        anular(anulada);

        List<VendaResumo> recentes = consultas.listarRecentes(10, null);

        assertEquals(1, recentes.size());
        assertEquals(concluida.getNumeroVenda(), recentes.get(0).numeroVenda());
    }

    @Test
    void listarRecentesComLimiteZeroOuNegativoELancaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> consultas.listarRecentes(0, null));
        assertThrows(IllegalArgumentException.class, () -> consultas.listarRecentes(-3, null));
    }
}