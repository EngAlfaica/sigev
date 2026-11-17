# Testes realizados

## Como executar

```bash
mvn clean test                 # testes unitários (sem base de dados)
mvn test "-Dtest=*IT"          # testes de integração (precisam da base sigev_test)
```

## Testes unitários

Resultado de `mvn clean test`: **252 testes, 0 falhas, 0 erros** (`BUILD SUCCESS`).

| Classe de teste | Testes |
|---|---|
| `domain.MovimentoStockTest` | 2 |
| `domain.VendaTest` | 11 |
| `presentation.CarrinhoTableModelTest` | 5 |
| `presentation.CategoriaTableModelTest` | 8 |
| `presentation.ClienteTableModelTest` | 8 |
| `presentation.MovimentoStockTableModelTest` | 8 |
| `presentation.ProdutoTableModelTest` | 9 |
| `presentation.UtilizadorTableModelTest` | 8 |
| `presentation.VendaResumoTableModelTest` | 7 |
| `security.BCryptPasswordHasherTest` | 9 |
| `service.AuthServiceTest` | 10 |
| `service.CategoriaServiceTest` | 14 |
| `service.ClienteServiceTest` | 14 |
| `service.DashboardServiceTest` | 7 |
| `service.ProdutoServiceTest` | 20 |
| `service.RelatorioServiceTest` | 21 |
| `service.SessaoTest` | 5 |
| `service.StockServiceTest` | 15 |
| `service.UtilizadorServiceTest` | 24 |
| `service.VendaServiceTest` | 27 |
| `util.ComprovativoVendaTest` | 6 |
| `util.ExportadorCsvTest` | 7 |
| `util.FormatoMoedaTest` | 7 |
| **Total** | **252** |

Os serviços são testados com repositórios em memória (sem base de dados), o que verifica as regras de negócio e as permissões de forma isolada.

## Testes de integração

Correm contra a base `sigev_test` e testam os repositórios JDBC com SQL real. Total esperado: **69 testes**.

| Classe | Testes | O que verifica | Resultado |
|---|---|---|---|
| `CategoriaRepositoryJDBCIT` | 5 | Id gerado, procura sem distinguir maiúsculas, nome duplicado, desactivação, pesquisa | 0 falhas (execução de 17/11/2026) |
| `ClienteRepositoryJDBCIT` | 9 | Campos opcionais, actualização, ordenação, pesquisa, desactivar e reactivar, ids inexistentes | 0 falhas (execução de 17/11/2026) |
| `ProdutoRepositoryJDBCIT` | 6 | Persistência por código, código duplicado, stock baixo, actualizar sem mexer no stock, pesquisa, desactivação | 0 falhas (execução de 17/11/2026) |
| `UtilizadorRepositoryJDBCIT` | 8 | Nome de utilizador duplicado, actualização sem alterar o hash nem o login, nova palavra-passe, desactivação, contagem de administradores | 0 falhas (execução de 17/11/2026) |
| `MovimentoStockRepositoryJDBCIT` | 8 | Entradas e ajustes, ajuste para zero, rollback se falhar a gravação do movimento, histórico, entradas em paralelo sem perder quantidades | 0 falhas (execução de 17/11/2026) |
| `VendaRepositoryJDBCIT` | 12 | Venda, itens, stock e movimentos numa transacção, recusas e rollback, preço histórico, vendas em paralelo e sem deadlock | 0 falhas (execução de 17/11/2026) |
| `ConsultaVendasRepositoryJDBCIT` | 10 | Resumo e vendas recentes: filtro por utilizador, vendas anuladas ignoradas, período semiaberto, limite inválido | 0 falhas (execução de 17/11/2026) |
| `RelatorioVendasRepositoryJDBCIT` | 11 | Vendas por período e produtos mais vendidos: soma, ordenação, desempate, limite, filtros | 11 testes, 0 falhas (execução de 11/11/2026) |

## Cobertura dos testes exigidos

| Tema | Testes |
|---|---|
| Validação dos campos de produtos | `ProdutoServiceTest` |
| Cálculo de subtotais e do total de uma venda | `VendaTest` |
| Rejeição de quantidades inválidas | `VendaTest`, `VendaServiceTest` |
| Rejeição de stock insuficiente | `VendaRepositoryJDBCIT.stockInsuficienteRecusaAVendaInteiraENadaFicaGravado`, `VendaServiceTest` |
| Rejeição de produto inactivo ou inexistente | `VendaRepositoryJDBCIT` (`produtoDesactivadoERecusado`, `produtoInexistenteERecusado`) |
| Persistência de produtos | `ProdutoRepositoryJDBCIT` |
| Registo de uma venda com vários itens | `VendaRepositoryJDBCIT.registarGravaVendaItensStockEMovimentosNumaTransaccao` |
| Actualização do stock | a mesma venda, `MovimentoStockRepositoryJDBCIT`, `StockServiceTest` |
| Preço histórico dos itens | `VendaRepositoryJDBCIT.oPrecoDeUmaVendaAntigaNaoMudaQuandoOProdutoMudaDePreco` |
| Rollback quando ocorre uma falha | `VendaRepositoryJDBCIT.falhaAMeioDaTransaccaoDesfazTudoOQueJaTinhaSidoGravado`, `clienteInexistenteFalhaENadaFicaGravado`; `MovimentoStockRepositoryJDBCIT.falhaAoGravarOMovimentoDesfazAActualizacaoDoStock` |
| Concorrência (sem stock negativo nem deadlock) | `VendaRepositoryJDBCIT.vendasEmParaleloNuncaVendemMaisDoQueExiste`, `vendasComOsMesmosProdutosEmOrdemOpostaNaoFicamEmDeadlock`; `MovimentoStockRepositoryJDBCIT.entradasEmParaleloNaoPerdemQuantidades` |
| Permissões | `AuthServiceTest`, `SessaoTest`, `StockServiceTest`, `UtilizadorServiceTest`, `RelatorioServiceTest` |
| Histórico, relatório e detalhe da venda | `RelatorioServiceTest`, `ConsultaVendasRepositoryJDBCIT`, `RelatorioVendasRepositoryJDBCIT` |
| Exportação CSV | `ExportadorCsvTest` |
| Erros de ligação à base de dados | Sem teste automatizado; verificado manualmente (ver abaixo) |

## Testes manuais

| Teste | Resultado |
|---|---|
| Criar o primeiro administrador no arranque | [ ] |
| Registar uma venda com vários produtos e ver o comprovativo | [ ] |
| Venda recusada por stock insuficiente | [ ] |
| Parar o PostgreSQL e arrancar a aplicação: aparece uma mensagem de erro com as opções *Tentar de novo* e *Sair* | [ ] |
| Arrancar sem `application.properties` nem variáveis: aparece a mensagem de configuração em falta | [ ] |
| Pesquisar um período e cancelar a pesquisa | [ ] |
| Abrir o detalhe de uma venda | [ ] |
| Exportar o histórico e o relatório e abrir no Excel | [ ] |
| Entrar como vendedor e confirmar que só vê as suas vendas | [ ] |