# Requisitos do SIGEV

## Requisitos funcionais

| ID | Requisito | Estado |
|---|---|---|
| RF-01 | Iniciar sessão com nome de utilizador e palavra-passe, com mensagem clara se as credenciais estiverem erradas | Implementado |
| RF-02 | Perfis `ADMIN` e `VENDEDOR`, com permissões verificadas na camada de serviços | Implementado |
| RF-03 | Terminar sessão | Implementado |
| RF-04 | Criar o primeiro administrador no arranque, sem credenciais fixas no repositório | Implementado |
| RF-05 | Gerir utilizadores (criar, perfis, redefinir palavra-passe), só para administradores | Implementado |
| RF-06 | Gerir categorias (criar, listar, pesquisar, editar, desactivar), sem nomes duplicados | Implementado |
| RF-07 | Gerir produtos (código único, preço, stock, stock mínimo, categoria, estado), com pesquisa, filtro e indicação de stock baixo | Implementado |
| RF-08 | Gerir clientes (criar, consultar, editar, pesquisar, desactivar) | Implementado |
| RF-09 | Registar vendas com vários produtos, quantidades, cliente opcional, utilizador responsável, confirmação ou cancelamento e comprovativo | Implementado |
| RF-10 | Guardar em cada item o preço unitário praticado no momento da venda | Implementado |
| RF-11 | Recusar quantidades menores ou iguais a zero, produtos inactivos e stock insuficiente | Implementado |
| RF-12 | Gravar a venda, os itens e o desconto de stock numa única transacção, com rollback em caso de falha e sem stock negativo | Implementado |
| RF-13 | Registar movimentos de stock (entrada, saída e ajuste) mantendo o histórico | Implementado |
| RF-14 | Painel inicial com produtos activos, produtos com stock baixo, vendas e valor do dia e vendas recentes, lidos da base de dados | Implementado |
| RF-15 | Listar vendas por intervalo de datas | Implementado |
| RF-16 | Consultar o detalhe de uma venda (itens, preços e total) | Implementado |
| RF-17 | Relatório por datas: número de vendas, total, valor médio por venda, lista de vendas e produtos mais vendidos | Implementado |
| RF-18 | Exportar o histórico e o relatório para CSV | Implementado |
| RF-19 | O vendedor vê só as suas vendas; o administrador vê as de todos | Implementado |
| RF-20 | Anular uma venda com reversão do stock | Não implementado (melhoria futura) |

Vendas concluídas nunca são eliminadas fisicamente.

## Requisitos não funcionais

| ID | Categoria | Requisito |
|---|---|---|
| RNF-01 | Segurança | Palavras-passe com hash BCrypt e salt; SQL sempre parametrizado; palavra-passe da base de dados fora do código e do Git |
| RNF-02 | Integridade | Restrições no esquema (chaves, unicidade, preços e quantidades válidos) e transacções JDBC nas vendas |
| RNF-03 | Responsividade | Consultas, relatórios e gravação de ficheiros fora da Event Dispatch Thread, com indicador de progresso |
| RNF-04 | Manutenção | Arquitectura em camadas; serviços dependem de interfaces e não de classes JDBC |
| RNF-05 | Testabilidade | Regras de negócio testáveis sem base de dados, com repositórios em memória; testes de integração separados |
| RNF-06 | Portabilidade | Java 21 ou superior, PostgreSQL 16 ou superior, Maven |
| RNF-07 | Usabilidade | Validação antes de gravar, mensagens de sucesso e de erro em linguagem clara, tabelas legíveis |
| RNF-08 | Rigor numérico | Valores monetários com `BigDecimal` em Java e `NUMERIC` no PostgreSQL |