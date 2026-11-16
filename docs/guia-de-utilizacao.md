# Guia de utilização do SIGEV

## Primeiro arranque

1. Prepare a base de dados e a configuração (ver o `README.md`) e execute `mvn compile exec:java`.
2. Se ainda não existir nenhum utilizador, abre o ecrã de **Configuração inicial**: crie o primeiro administrador.
3. Entre com o nome de utilizador e a palavra-passe.

No cabeçalho vê o seu nome e o perfil. O botão **Terminar sessão** volta ao login.

## Separadores

| Separador | Quem vê | Para que serve |
|---|---|---|
| Início | Todos | Produtos activos, produtos com stock baixo, vendas e valor de hoje, vendas recentes |
| Vendas | Todos | Registar uma venda |
| Historico e relatorios | Todos | Consultar vendas, ver o detalhe e gerar relatórios |
| Categorias | Todos (só o administrador altera) | Gerir categorias |
| Produtos | Todos (só o administrador altera) | Gerir produtos |
| Stock | Administrador | Entradas e ajustes de stock, com histórico |
| Clientes | Todos (só o administrador altera) | Gerir clientes |
| Utilizadores | Administrador | Criar utilizadores, definir perfis e redefinir palavras-passe |

O vendedor vê no Início, no histórico e nos relatórios **só as suas vendas**.

## Registar uma venda

1. Abra **Vendas**.
2. Pesquise o produto (a lista filtra enquanto escreve). O stock baixo aparece a vermelho.
3. Seleccione o produto, escreva a quantidade e carregue em **Adicionar ao carrinho** (ou faça duplo clique no produto).
4. No carrinho, use **Alterar quantidade** ou **Remover** se for preciso.
5. Escolha o **cliente**, ou deixe *Cliente ocasional*.
6. Carregue em **Confirmar venda**. Aparece o comprovativo e o stock é descontado.
7. **Cancelar venda** deita fora o carrinho (nada foi gravado).

Se a venda for recusada (sem stock, produto desactivado ou preço alterado), aparece uma mensagem e o ecrã actualiza-se com os valores actuais.

## Consultar vendas e relatórios

1. Abra **Historico e relatorios**.
2. Escreva as datas em `dd/mm/aaaa`, ou use **Hoje**, **Ultimos 7 dias** ou **Este mes**, e carregue em **Pesquisar**.
3. Veja os três números (vendas, total vendido, valor médio por venda), a lista de vendas e os produtos mais vendidos.
4. Duplo clique numa venda (ou **Ver detalhes da venda**) mostra os itens e o total. Esc fecha o diálogo.
5. **Cancelar** interrompe uma pesquisa em curso; o ecrã mantém os dados anteriores.
6. **Exportar vendas (CSV)** e **Exportar relatorio (CSV)** gravam um ficheiro que abre no Excel.

## Gerir categorias, produtos, clientes, stock e utilizadores (administrador)

Em cada separador, use os botões e os formulários do próprio painel para criar, editar e desactivar. Os dados são validados antes de gravar e, em caso de erro, aparece uma mensagem a explicar o que corrigir. Regras úteis:

- Um produto **não** se apaga: desactiva-se. Os produtos desactivados deixam de aparecer na venda.
- O código do produto e o nome da categoria não podem repetir-se.
- O stock nunca fica negativo.
- Em **Utilizadores** pode definir o perfil e redefinir a palavra-passe.

## Problemas comuns

| Problema | O que fazer |
|---|---|
| Mensagem de configuração em falta | Crie `configuracao/application.properties` ou defina `SIGEV_DB_USER` e `SIGEV_DB_PASSWORD` |
| Erro de ligação ao arrancar | Confirme que o PostgreSQL está activo e que a base `sigev_db` existe; use *Tentar de novo* |
| Erro ao exportar para CSV | Feche o ficheiro no Excel e volte a exportar |