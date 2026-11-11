package mz.sigev.service;

import mz.sigev.domain.ProdutoVendido;
import mz.sigev.domain.ResumoVendas;
import mz.sigev.domain.VendaResumo;
import mz.sigev.repository.ConsultaVendasRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Implementacao FALSA de ConsultaVendasRepository, so para testes. Nao calcula nada: devolve o que o
 * teste lhe mandou devolver, e GUARDA os argumentos com que foi chamada, para o teste poder verificar
 * que o servico pediu o periodo e o filtro certos. (As consultas SQL a serio estao nos testes de integracao.)
 */
class ConsultaVendasRepositoryEmMemoria implements ConsultaVendasRepository {

    // O que o teste manda devolver
    ResumoVendas resumo = new ResumoVendas(0, new BigDecimal("0.00"));
    List<VendaResumo> recentes = List.of();
    List<VendaResumo> vendasDoPeriodo = List.of();
    List<ProdutoVendido> maisVendidos = List.of();

    // O que o servico pediu
    int totalChamadas;
    LocalDateTime ultimoDesde;
    LocalDateTime ultimoAte;
    Long utilizadorDoResumo;
    Long utilizadorDasRecentes;
    int ultimoLimite;
    Long utilizadorDasVendasDoPeriodo;
    Long utilizadorDosMaisVendidos;
    int limiteDosMaisVendidos;

    @Override
    public ResumoVendas resumir(LocalDateTime desde, LocalDateTime ate, Long utilizadorId) {
        totalChamadas++;
        ultimoDesde = desde;
        ultimoAte = ate;
        utilizadorDoResumo = utilizadorId;
        return resumo;
    }

    @Override
    public List<VendaResumo> listarRecentes(int limite, Long utilizadorId) {
        totalChamadas++;
        ultimoLimite = limite;
        utilizadorDasRecentes = utilizadorId;
        return recentes;
    }

    @Override
    public List<VendaResumo> listarPorPeriodo(LocalDateTime desde, LocalDateTime ate, Long utilizadorId) {
        totalChamadas++;
        ultimoDesde = desde;
        ultimoAte = ate;
        utilizadorDasVendasDoPeriodo = utilizadorId;
        return vendasDoPeriodo;
    }

    @Override
    public List<ProdutoVendido> produtosMaisVendidos(LocalDateTime desde, LocalDateTime ate,
                                                     Long utilizadorId, int limite) {
        totalChamadas++;
        ultimoDesde = desde;
        ultimoAte = ate;
        utilizadorDosMaisVendidos = utilizadorId;
        limiteDosMaisVendidos = limite;
        return maisVendidos;
    }
}