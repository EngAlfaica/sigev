package mz.sigev.service;

import mz.sigev.domain.EstadoVenda;
import mz.sigev.domain.Venda;
import mz.sigev.repository.VendaRepository;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Implementacao FALSA de VendaRepository, so para testes: guarda as vendas na memoria.
 * NAO desconta stock nem verifica regras (isso e trabalho da transaccao JDBC, ja testada nos testes
 * de integracao). Serve para o VendaService poder ser testado sem base de dados, e permite
 * PROGRAMAR uma falha, para testar a traducao das recusas em mensagens.
 */
class VendaRepositoryEmMemoria implements VendaRepository {

    private final Map<Long, Venda> dados = new LinkedHashMap<>();
    private long proximoId = 1;
    private RuntimeException falhaProgramada;

    /** A proxima chamada a registar() lanca esta excepcao (em vez de gravar). */
    void programarFalha(RuntimeException falha) {
        this.falhaProgramada = falha;
    }

    /** Quantas vendas foram registadas: os testes usam-no para provar que NADA foi gravado. */
    int totalVendas() {
        return dados.size();
    }

    @Override
    public Venda registar(Venda venda) {
        if (falhaProgramada != null) {
            throw falhaProgramada;
        }
        if (venda.getItens().isEmpty()) {
            throw new IllegalArgumentException("Uma venda precisa de pelo menos um item.");
        }
        if (venda.getUtilizadorId() == null) {
            throw new IllegalArgumentException("A venda precisa do utilizador que a regista.");
        }
        venda.setId(proximoId++);
        venda.setNumeroVenda(String.format("V%06d", venda.getId()));
        venda.setDataVenda(LocalDateTime.now());
        venda.setTotal(venda.calcularTotal());
        venda.setEstado(EstadoVenda.CONCLUIDA);
        dados.put(venda.getId(), venda);
        return venda;
    }

    @Override
    public Optional<Venda> procurarPorId(long id) {
        return Optional.ofNullable(dados.get(id));
    }
}