# Relatório técnico — SIGEV

**Cadeira:** Programação Orientada a Objectos II
**Grupo:** Alfaica, Keen Anastacio; Lima, Laercio Alexadrandre Dias; Francisco, Liroy Pita
**Docente:** Eng.Ruben Manhica
**Data de entrega:** 18/11/2026

## 1. Introdução

O SIGEV é uma aplicação desktop de gestão de vendas, feita em Java com interface Swing e persistência real em PostgreSQL. Permite gerir categorias, produtos, clientes e stock, registar vendas com vários artigos, consultar o histórico e gerar relatórios por datas. O repositório está no GitHub e no GitLab (`EngAlfaica/sigev`).

## 2. Arquitectura em camadas

O código está dividido em `presentation`, `service`, `domain`, `repository`, `persistence`, `config`, `security` e `util`. Cada camada tem uma responsabilidade e depende só da seguinte:

- A apresentação não tem SQL nem regras de negócio: só mostra, lê eventos e chama serviços.
- Os serviços concentram as regras e as permissões. Assim a regra "o vendedor só vê as suas vendas" existe num só sítio e vale para qualquer janela.
- A persistência é a única camada que conhece JDBC e SQL.

Detalhes e diagramas em [`arquitectura.md`](arquitectura.md).

## 3. Interfaces Java

**Finalidade.** Uma interface define um contrato: *o que* se pode fazer, sem dizer *como*. No SIGEV, o pacote `repository` só tem interfaces (por exemplo `VendaRepository` e `ConsultaVendasRepository`).

**Interface contra classe concreta.** Uma classe concreta tem estado e código (`VendaRepositoryJDBC` abre ligações e executa SQL). Uma interface só tem as assinaturas dos métodos. Uma classe pode implementar várias interfaces, e quem usa a interface não sabe nada da implementação.

**Vantagem.** A separação entre contrato e implementação permite trocar o JDBC por outra coisa sem alterar as regras de negócio, e testar os serviços sem base de dados.

**Exemplo do projecto.** O `RelatorioService` depende de `ConsultaVendasRepository` e `VendaRepository`. Em produção, o `Main` entrega-lhe as versões JDBC. No `RelatorioServiceTest`, entregam-se versões em memória que guardam os argumentos com que foram chamadas, e os 21 testes verificam as regras do serviço sem tocar na base de dados.

A ligação entre as peças faz-se por **construtor** (injecção de dependências simples), sem frameworks.

## 4. Java Swing e tratamento de eventos

A interface usa `JFrame` (janela principal), `JPanel` por módulo, `JTabbedPane` para os módulos, `JTable` com modelos próprios (`AbstractTableModel`), `JComboBox`, `JTextField`, `JPasswordField`, `JSplitPane` e diálogos modais. Os eventos estão distribuídos por mecanismos adequados, e não num ficheiro único:

| Evento | Onde se usa |
|---|---|
| `ActionListener` | Botões e a tecla Enter nos campos (adicionar ao carrinho, pesquisar, exportar, terminar sessão) |
| `DocumentListener` | Pesquisa de produtos enquanto se escreve, com um pequeno atraso |
| `ListSelectionListener` | Activar ou desactivar botões conforme haja uma linha seleccionada |
| `MouseListener` | Duplo clique para adicionar um produto ou abrir o detalhe de uma venda |
| `ChangeListener` | Recarregar os dados ao mudar de separador |

Toda a criação e actualização de componentes acontece na Event Dispatch Thread.

## 5. Threads e SwingWorker

Todo o acesso aos serviços e à base de dados corre fora da EDT:

- A classe `Tarefa` encapsula um `SwingWorker`: `doInBackground()` faz o trabalho e `done()` devolve o resultado, o erro e o fim à EDT, onde se restaura a interface.
- O ecrã de **histórico e relatórios** usa um `SwingWorker` próprio com **barra de progresso** (duas etapas) e botão **Cancelar**. Se uma pesquisa é cancelada ou falha, o ecrã conserva a anterior.
- Se o utilizador pesquisa de novo durante uma pesquisa, a anterior é cancelada e a resposta atrasada é ignorada.
- Durante a gravação de um CSV, os botões de exportar ficam desactivados.

**Como se verifica o benefício.** Durante uma pesquisa a janela continua a responder: pode-se arrastá-la, mudar de separador e carregar em **Cancelar**, e a barra mantém-se animada. Se a mesma consulta corresse na EDT, a janela ficaria congelada até acabar.

## 6. Base de dados

O esquema tem 7 tabelas (`utilizadores`, `categorias`, `produtos`, `clientes`, `vendas`, `itens_venda`, `movimentos_stock`), com chaves primárias e estrangeiras, unicidade, restrições de preço e quantidade, índices e datas de registo. As cardinalidades estão em [`arquitectura.md`](arquitectura.md).

**PostgreSQL em vez de MySQL.** O grupo escolheu o PostgreSQL por ser uma base de dados relacional robusta e de código aberto, com forte suporte a transacções e ao controlo de concorrência, que são o núcleo da operação mais crítica do sistema: a venda. Do ponto de vista técnico, o PostgreSQL oferece `NUMERIC` exacto para valores monetários, colunas `IDENTITY`, restrições `CHECK`, índices sobre expressões (nome de categoria único sem distinguir maiúsculas) e bloqueio de linhas em transacções, que o projecto usa nas vendas.

## 7. Integridade das vendas

A confirmação de uma venda é a operação mais crítica e corre numa **única transacção JDBC**: verifica os produtos com as linhas bloqueadas, confirma preço e stock suficiente, grava a venda e os itens, desconta o stock e grava os movimentos de saída. Se qualquer passo falhar, faz rollback. O bloqueio das linhas impede que duas vendas simultâneas vendam a mesma unidade, e o stock mostrado na interface nunca é a fonte da verdade. A venda recebida só é preenchida com o id, o número, a data e o total depois de a transacção terminar bem.

## 8. Segurança

Palavras-passe com BCrypt e salt, nunca em texto simples nem no código; permissões na camada de serviços; SQL parametrizado; configuração da base de dados por variáveis de ambiente ou ficheiro local excluído do Git; e primeiro administrador criado no arranque, sem credenciais fixas.

## 9. Testes

252 testes unitários passam sem base de dados (os serviços são testados com repositórios em memória). Existem também 69 testes de integração dos repositórios JDBC, executados à parte contra a base `sigev_test`, que incluem transacções, rollback e vendas em paralelo (sem stock negativo nem deadlock). Ver [`testes.md`](testes.md).

## 10. Limitações e melhorias futuras

- Anulação de vendas com reversão de stock (o esquema já tem o estado `ANULADA`).
- O cancelamento da pesquisa não interrompe uma consulta SQL já enviada.
- Gerar um `.jar` executável com as dependências.

## 11. Trabalho em grupo e Git

Branches `main`, `develop` e `feature/*`, com commits pequenos (`feat:`, `fix:`, `test:`, `docs:`).

## 12. Conclusão

O SIGEV cumpre os requisitos funcionais, com arquitectura em camadas, interfaces reais, persistência transaccional, tarefas em segundo plano e testes automatizados. 