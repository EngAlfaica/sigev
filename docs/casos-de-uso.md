# Casos de uso do SIGEV

![Diagrama de casos de uso](diagramas/casos-de-uso.png)

## Actores

| Actor | Descrição |
|---|---|
| Vendedor | Regista vendas e consulta produtos e clientes. Vê só as suas vendas |
| Administrador | Faz tudo o que o vendedor faz, mais a gestão de categorias, produtos, clientes, stock e utilizadores. Vê as vendas de todos |

## Lista de casos de uso

| ID | Caso de uso | Actor |
|---|---|---|
| UC-01 | Iniciar e terminar sessão | Vendedor, Administrador |
| UC-02 | Configuração inicial (primeiro administrador) | Administrador |
| UC-03 | Ver o painel inicial | Vendedor, Administrador |
| UC-04 | Registar venda | Vendedor, Administrador |
| UC-05 | Consultar o histórico de vendas | Vendedor, Administrador |
| UC-06 | Ver o detalhe de uma venda (estende UC-05) | Vendedor, Administrador |
| UC-07 | Gerar relatório por datas | Vendedor, Administrador |
| UC-08 | Exportar para CSV (estende UC-05 e UC-07) | Vendedor, Administrador |
| UC-09 | Consultar produtos, categorias e clientes | Vendedor, Administrador |
| UC-10 | Gerir categorias | Administrador |
| UC-11 | Gerir produtos | Administrador |
| UC-12 | Gerir clientes | Administrador |
| UC-13 | Gerir stock (entradas e ajustes) | Administrador |
| UC-14 | Gerir utilizadores | Administrador |

## UC-01 Iniciar e terminar sessão

- **Pré-condição:** existe pelo menos um utilizador activo.
- **Fluxo principal:** o utilizador escreve o nome e a palavra-passe → o sistema verifica o hash → abre o painel principal com o nome e o perfil no cabeçalho. Para sair, usa **Terminar sessão**, que volta ao login.
- **Alternativo:** credenciais incorrectas → mensagem clara e o utilizador pode tentar de novo.

## UC-02 Configuração inicial

- **Pré-condição:** a base de dados não tem nenhum utilizador.
- **Fluxo principal:** no arranque, o sistema detecta que não há utilizadores → mostra o ecrã de configuração inicial → o utilizador cria o primeiro administrador → o sistema passa ao login.
- **Alternativo:** erro de ligação à base de dados → mensagem com as opções *Tentar de novo* e *Sair*.

## UC-04 Registar venda

- **Pré-condição:** o utilizador iniciou sessão e há produtos activos.
- **Fluxo principal:**
  1. Pesquisa e selecciona um produto.
  2. Indica a quantidade e adiciona ao carrinho (se o produto já estiver no carrinho, soma a quantidade).
  3. Altera ou remove itens, se quiser.
  4. Escolhe o cliente (opcional: por omissão é cliente ocasional).
  5. Confirma a venda.
  6. O sistema grava a venda, os itens e o desconto de stock numa só transacção e mostra o comprovativo.
- **Alternativos:**
  - Quantidade inválida → mensagem; o carrinho não muda.
  - Venda recusada (stock insuficiente, produto inactivo ou preço alterado) → mensagem do serviço e o ecrã recarrega com os valores actuais; nada fica gravado.
  - Cancelar → o carrinho é deitado fora (nada foi gravado).

## UC-05 Consultar o histórico de vendas

- **Fluxo principal:** o utilizador escolhe o período (datas ou atalhos *Hoje*, *Últimos 7 dias*, *Este mês*) → pesquisa → o sistema calcula em segundo plano, com barra de progresso → mostra os números, a lista de vendas e os produtos mais vendidos.
- **Alternativos:**
  - Datas inválidas ou data inicial depois da final → mensagem junto ao seletor.
  - **Cancelar** durante a pesquisa → o ecrã mantém os dados da pesquisa anterior.
  - Vendedor → só vê as suas vendas.

## UC-06 Ver o detalhe de uma venda

- **Fluxo principal:** duplo clique numa venda (ou **Ver detalhes da venda**) → o sistema carrega a venda com os itens → mostra número, data, vendedor, cliente, estado, itens (código, produto, preço, quantidade, subtotal) e total.
- **Alternativos:** a venda já não existe → mensagem. Um vendedor não consegue abrir a venda de outro utilizador.

## UC-07 e UC-08 Gerar relatório e exportar

- **Fluxo principal:** com um período pesquisado, o utilizador vê número de vendas, total vendido, valor médio por venda e os 10 produtos mais vendidos por unidades. Os botões **Exportar vendas (CSV)** e **Exportar relatório (CSV)** pedem o local do ficheiro e gravam-no em segundo plano.
- **Alternativos:** o ficheiro já existe → pede confirmação para substituir. Erro ao gravar (por exemplo, ficheiro aberto no Excel) → mensagem com o motivo.

## UC-13 Gerir stock

- **Pré-condição:** o utilizador é administrador (o serviço recusa os restantes).
- **Fluxo principal:** regista uma entrada ou um ajuste de stock de um produto → o sistema actualiza a quantidade e guarda o movimento (quantidade anterior, posterior, motivo e utilizador).
- **Alternativo:** movimento que deixaria o stock negativo → recusado.