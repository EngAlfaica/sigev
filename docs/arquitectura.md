# Arquitectura do SIGEV

## 1. Camadas

![Arquitectura em camadas](diagramas/arquitectura-camadas.png)

| Camada | Pacote | Responsabilidade |
|---|---|---|
| Apresentação | `presentation` | Janelas, painéis, tabelas, eventos e mensagens. Não tem SQL nem regras de negócio |
| Serviços | `service` | Regras de negócio, validações e permissões (`Sessao`) |
| Domínio | `domain` | Entidades (`Venda`, `ItemVenda`, `Produto`, ...) e objectos de leitura (`VendaResumo`, `RelatorioVendas`, ...) |
| Contratos | `repository` | Interfaces de acesso aos dados |
| Persistência | `persistence` | Implementação JDBC das interfaces, com `PreparedStatement` |
| Configuração | `config` | `DatabaseConfig` e `ConnectionFactory` |
| Apoio | `security`, `util` | Hash BCrypt, formato de moeda, comprovativo e exportação CSV |

Regra de dependência: `presentation → service → repository (interfaces) ← persistence`. O domínio é usado por todas as camadas.

## 2. Interfaces e injecção de dependências

![Interfaces](diagramas/classes-interfaces.png)

Um serviço recebe as interfaces de que precisa **no construtor**. Exemplo real: o `RelatorioService` recebe um `ConsultaVendasRepository`, um `VendaRepository` e uma `Sessao`, e não sabe se por trás está JDBC ou outra coisa.

```java
RelatorioService relatorioService = new RelatorioService(consultas, vendas, sessao);
```

Quem escolhe a implementação é o `Main`, e mais ninguém. Nos testes unitários, o `RelatorioServiceTest` usa versões em memória (`ConsultaVendasRepositoryEmMemoria`, `VendaRepositoryEmMemoria`) sem alterar uma linha do serviço.

## 3. Domínio

![Classes do domínio](diagramas/classes-dominio.png)

Uma `Venda` é primeiro o **carrinho** (tem itens e total, mas não tem id, número, data nem estado) e passa a venda registada quando o repositório a grava. Cada `ItemVenda` guarda o preço unitário do momento.

## 4. Fluxo de uma venda

![Sequência de confirmar venda](diagramas/sequencia-confirmar-venda.png)

A confirmação corre fora da EDT. O `VendaRepositoryJDBC` abre uma transacção, verifica os produtos com as linhas bloqueadas, grava a venda e os itens, desconta o stock e grava os movimentos de saída. Se qualquer passo falhar, faz rollback e não fica nada gravado. O repositório só preenche o id, o número, a data e o total da venda **depois** de a transacção terminar bem.

## 5. Concorrência

![Sequência de pesquisa com SwingWorker](diagramas/sequencia-swingworker.png)

- A classe `Tarefa` encapsula um `SwingWorker`: o trabalho corre fora da EDT e o resultado, o erro e o fim voltam à EDT. É usada em todos os acessos a serviços dos painéis e nas exportações CSV.
- O ecrã de histórico e relatórios usa um `SwingWorker` próprio (`Carregamento`) porque precisa de **progresso** e **cancelamento**: duas etapas (resumo e lista), `publish()` entre elas e `isCancelled()` antes de cada etapa.
- Os resultados só aparecem quando as duas etapas terminam. Se for cancelada ou falhar, o ecrã mantém a pesquisa anterior, completa e coerente.
- Regra: o trabalho em segundo plano nunca toca em componentes Swing.

## 6. Modelo de dados

![Diagrama entidade-relacionamento](diagramas/er-base-dados.png)

| Relação | Cardinalidade |
|---|---|
| Categoria → Produtos | 1 para N |
| Cliente → Vendas | 1 para N (cliente opcional na venda) |
| Utilizador → Vendas | 1 para N |
| Venda → Itens | 1 para N (pelo menos 1 item) |
| Produto → Itens de venda | 1 para N |
| Produto → Movimentos de stock | 1 para N |

Restrições principais (em `database/schema.sql`):

- Preço de venda maior que zero; stock e stock mínimo não negativos; quantidade do item maior que zero.
- Código de produto único; nome de categoria único sem distinguir maiúsculas; nome de utilizador único.
- Perfil `ADMIN` ou `VENDEDOR`; estado da venda `CONCLUIDA` ou `ANULADA`; tipo de movimento `ENTRADA`, `SAIDA` ou `AJUSTE`.
- Um produto só pode aparecer uma vez em cada venda.
- Valores monetários em `NUMERIC`; chaves com `GENERATED ALWAYS AS IDENTITY`.

## 7. Segurança

- Palavras-passe com BCrypt (`at.favre.lib:bcrypt`); a entidade `Utilizador` tem uma cópia sem o hash para andar pela interface e pela sessão.
- Permissões na camada de serviços (`Sessao.exigirAutenticado()` e `exigirAdmin()`), e não apenas escondendo botões.
- SQL sempre parametrizado.
- A configuração da base de dados vem de variáveis de ambiente ou de um ficheiro local excluído do Git.
- A exportação CSV neutraliza textos que começam por `=`, `+`, `-` ou `@`, para o Excel não os executar como fórmulas.