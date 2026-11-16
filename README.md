# SIGEV — Sistema Integrado de Gestão de Vendas

Aplicação desktop para pequenas e médias empresas que permite gerir categorias, produtos, clientes, vendas e stock, consultar o histórico de vendas e gerar relatórios por datas.

Projecto da cadeira de Programação Orientada a Objectos II (POO II), desenvolvido em grupo.

## Funcionalidades

- **Autenticação** com perfis `ADMIN` e `VENDEDOR`. As palavras-passe são guardadas com hash BCrypt, nunca em texto simples.
- **Categorias, produtos e clientes**: criar, consultar, editar, pesquisar e desactivar.
- **Vendas**: carrinho com vários produtos, cliente opcional, total calculado, confirmação numa única transacção JDBC e comprovativo.
- **Stock**: desconto automático em cada venda, entradas e ajustes, com histórico de movimentos. Nunca fica negativo.
- **Painel inicial**: produtos activos, produtos com stock baixo, vendas e valor do dia, vendas recentes.
- **Histórico e relatórios**: período por datas, números do período, lista de vendas, produtos mais vendidos e detalhe de cada venda (itens e total). A pesquisa corre em segundo plano (`SwingWorker`), com barra de progresso e botão **Cancelar**. Exporta para CSV (abre bem no Excel).

## Tecnologias

| Área | Tecnologia |
|---|---|
| Linguagem | Java (compilado para a versão 21) |
| Interface | Java Swing |
| Concorrência | `SwingWorker` |
| Base de dados | PostgreSQL, através de JDBC |
| Build | Maven |
| Testes | JUnit 5 |
| Controlo de versões | Git (GitHub e GitLab) |

### Dependências

Cada dependência tem uma justificação técnica; não há frameworks adicionais.

| Dependência | Versão | Para que serve |
|---|---|---|
| `org.postgresql:postgresql` | 42.7.4 | Driver JDBC oficial: permite à aplicação falar com o PostgreSQL |
| `at.favre.lib:bcrypt` | 0.10.2 | Hash de palavras-passe com salt (BCrypt), em Java puro, sem código nativo |
| `org.junit.jupiter:junit-jupiter` | 5.11.3 | Testes automatizados (só existe na fase de testes) |

Plugins Maven: `maven-compiler-plugin` 3.13.0, `maven-surefire-plugin` 3.5.1 e `exec-maven-plugin` 3.5.0 (para `mvn exec:java`).

## Arquitectura

O código está dividido em camadas, cada uma num pacote de `mz.sigev`:

| Pacote | Responsabilidade |
|---|---|
| `presentation` | Janelas, painéis, tabelas, eventos e mensagens |
| `service` | Regras de negócio, validações e permissões |
| `domain` | Entidades e objectos de leitura |
| `repository` | Interfaces (contratos) de acesso aos dados |
| `persistence` | Implementação JDBC dos repositórios, com SQL parametrizado |
| `config` | Configuração e ligações à base de dados |
| `security` | Hashing de palavras-passe |
| `util` | Formatação de moeda, comprovativo e exportação CSV |

Os serviços dependem das **interfaces** de `repository`, nunca das classes JDBC. O `Main` liga as peças por construtor (injecção de dependências simples).

![Arquitectura em camadas](docs/diagramas/arquitectura-camadas.png)

## Documentação

| Documento | Conteúdo |
|---|---|
| [`docs/requisitos.md`](docs/requisitos.md) | Requisitos funcionais e não funcionais |
| [`docs/casos-de-uso.md`](docs/casos-de-uso.md) | Casos de uso e fluxos principais |
| [`docs/arquitectura.md`](docs/arquitectura.md) | Camadas, interfaces, concorrência e modelo de dados |
| [`docs/relatorio-tecnico.md`](docs/relatorio-tecnico.md) | Decisões técnicas e a sua justificação |
| [`docs/guia-de-utilizacao.md`](docs/guia-de-utilizacao.md) | Como usar a aplicação |
| [`docs/testes.md`](docs/testes.md) | Lista de testes realizados |

Diagramas (UML) em `docs/diagramas/`: casos de uso, classes do domínio, interfaces, arquitectura em camadas, entidade-relacionamento e duas sequências (confirmar venda e pesquisa com `SwingWorker`).

## Requisitos

- JDK 21 ou superior
- Maven 3.9 ou superior
- PostgreSQL 16 ou superior

## Instalação

### 1. Obter o código

```bash
git clone https://github.com/EngAlfaica/sigev.git
cd sigev
```

### 2. Criar o utilizador e as bases de dados

Ligue-se ao PostgreSQL como administrador (`psql -U postgres -h localhost`) e execute, escolhendo a sua palavra-passe:

```sql
CREATE USER sigev_user WITH PASSWORD 'escolha-uma-palavra-passe';
CREATE DATABASE sigev_db OWNER sigev_user;
CREATE DATABASE sigev_test OWNER sigev_user;
```

`sigev_db` é a base da aplicação. `sigev_test` só é usada pelos testes de integração.

### 3. Criar as tabelas

```bash
psql -U sigev_user -h localhost -d sigev_db   -f database/schema.sql
psql -U sigev_user -h localhost -d sigev_test -f database/schema.sql
```

Opcional: dados de demonstração (categorias, produtos e clientes, sem utilizadores), só na base `sigev_db` e uma única vez:

```bash
psql -U sigev_user -h localhost -d sigev_db -f database/seed.sql
```

### 4. Configurar a ligação

A palavra-passe da base de dados **nunca** fica no código nem no Git. Há duas formas, por ordem de prioridade:

**a) Variáveis de ambiente**

| Variável | Significado |
|---|---|
| `SIGEV_DB_USER` | Utilizador (por exemplo `sigev_user`) |
| `SIGEV_DB_PASSWORD` | Palavra-passe |
| `SIGEV_DB_URL` | Opcional. Por omissão: `jdbc:postgresql://localhost:5432/sigev_db` |

**b) Ficheiro local** (excluído do Git): copie o modelo e edite-o.

```bash
cp configuracao/application.properties.example configuracao/application.properties
```

No Windows (PowerShell):

```powershell
Copy-Item configuracao\application.properties.example configuracao\application.properties
```

```properties
db.url=jdbc:postgresql://localhost:5432/sigev_db
db.user=sigev_user
db.password=a-sua-palavra-passe
```

Se faltar o utilizador ou a palavra-passe, a aplicação mostra uma mensagem a explicar o que fazer.

### 5. Compilar e testar

```bash
mvn clean test
```

Corre os testes unitários (252 no momento da entrega), que não precisam de base de dados.

Os testes de integração (classes `*IT`) **não** correm neste comando: precisam da base `sigev_test` e da configuração do passo 4, e executam-se à parte:

```bash
mvn test "-Dtest=*IT"
```

### 6. Executar

A partir da raiz do projecto (a configuração é lida de `configuracao/application.properties`, relativo à pasta onde se executa):

```bash
mvn compile exec:java
```

A classe principal (`mz.sigev.Main`) está definida no `pom.xml`.

### 7. Primeiro administrador

Quando a base não tem nenhum utilizador, a aplicação abre o ecrã de **Configuração inicial**, onde se cria o primeiro administrador. Não existem credenciais fixas no repositório.

## Utilização

| Perfil | O que pode fazer |
|---|---|
| Vendedor | Registar vendas, consultar produtos e clientes. No painel, no histórico e nos relatórios vê **só as suas vendas** |
| Administrador | Tudo o que o vendedor faz, mais gerir categorias, produtos, clientes, stock e utilizadores. Vê as vendas de todos |

As permissões são verificadas na camada de serviços, e não apenas escondendo botões. O guia completo está em [`docs/guia-de-utilizacao.md`](docs/guia-de-utilizacao.md).

## Estrutura de pastas

```
SIGEV/
├── src/
│   ├── main/java/mz/sigev/
│   │   ├── Main.java
│   │   ├── config/ domain/ persistence/ presentation/
│   │   └── repository/ security/ service/ util/
│   └── test/java/mz/sigev/
├── database/
│   ├── schema.sql
│   └── seed.sql
├── configuracao/
│   └── application.properties.example
├── docs/
│   ├── requisitos.md  casos-de-uso.md  arquitectura.md
│   ├── relatorio-tecnico.md  guia-de-utilizacao.md  testes.md
│   └── diagramas/
├── .gitignore
├── README.md
└── pom.xml
```

## Controlo de versões

- `main`: versão estável.
- `develop`: integração do trabalho.
- `feature/*`: um ramo por módulo (autenticação, clientes, vendas, stock, relatórios, ...).

Mensagens de commit: `feat:`, `fix:`, `test:` e `docs:` seguidos de uma descrição curta.

## Limitações conhecidas

- A **anulação de vendas** (com reversão do stock) não está implementada; fica como melhoria futura. O esquema já prevê o estado `ANULADA`.
- O botão **Cancelar** da pesquisa impede a etapa seguinte e descarta o resultado, mas uma consulta SQL que já tenha sido enviada à base de dados termina por si.
- O período do histórico e do relatório é lido em duas consultas separadas, sem transacção comum: se uma venda for registada entre elas, o número de vendas do cartão e o tamanho da lista podem diferir em uma até à pesquisa seguinte.
- O `.jar` gerado por `mvn package` não é executável (não inclui as dependências); a aplicação executa-se com `mvn compile exec:java`.

## Autores

- Alfaica, Keen Anastacio; Lima, Laercio Dias Alexandre; Francisco, Liroy Pita — Programação Orientada a Objectos II.