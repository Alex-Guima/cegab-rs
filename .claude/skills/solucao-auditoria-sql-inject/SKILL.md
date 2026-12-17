---
name: solucao-auditoria-sql-inject
description: Executa uma auditoria estática de SQL Injection (CWE-89/OWASP) em código-fonte de qualquer linguagem, seja um trecho, um arquivo, uma pasta ou um repositório. Rastreia cada entrada controlável (parâmetros HTTP, headers, cookies, arquivos, filas, APIs e argumentos públicos) por meio de análise interprocedural, desde a origem e a propagação até a construção do comando SQL e o sink de execução. Abrange JDBC, JPA/Hibernate, Spring JDBC, MyBatis, Entity Framework, Dapper, SQLAlchemy, Django ORM, PDO, drivers Node e Go e stored procedures. Classifica cada ocorrência como vulnerabilidade confirmada, risco potencial, falso positivo ou caso que requer análise adicional, sem confirmar falhas sem uma cadeia demonstrável. Propõe a correção mínima segura (bind variables ou allowlist para identificadores) e testes de regressão sem payloads destrutivos. Deve ser utilizada quando o usuário solicitar a revisão de DAO, repository, queries dinâmicas, SQL nativo, ORM ou acesso a banco quanto a SQL Injection.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: audit
  role: arquitetura
---

# Objetivo

Executar auditoria estática de SQL Injection com rastreabilidade `source -> propagação -> construção SQL -> sink`. Não classificar uma ocorrência como confirmada apenas por existir SQL dinâmico, concatenação, ORM ou query nativa.

# Fluxo obrigatório

1. Delimitar o escopo recebido: trecho, arquivo, conjunto de arquivos ou repositório.
2. Identificar linguagem, framework, driver, ORM e banco quando forem visíveis no código.
3. Se houver arquivos acessíveis, executar `scripts/scan_sql_injection.py` para triagem. Tratar os achados do script somente como candidatos.
4. Localizar sources, transformações, builders, métodos auxiliares e sinks.
5. Fazer análise interprocedural quando valores atravessarem controller, service, DAO, repository, helper ou wrapper.
6. Verificar se cada valor externo altera a estrutura SQL ou permanece como dado parametrizado.
7. Classificar cada ocorrência conforme `references/classificacao.md`.
8. Aplicar regras específicas da tecnologia em `references/linguagens-frameworks.md`.
9. Propor correção mínima segura, preservando o comportamento funcional.
10. Propor testes de regressão e segurança sem atacar sistemas reais.
11. Produzir o relatório conforme `references/modelo-relatorio.md`.

# Regras de precisão

- Exigir uma cadeia demonstrável antes de confirmar SQL Injection: entrada controlável, propagação, incorporação estrutural e execução.
- Marcar `REQUER ANÁLISE ADICIONAL` quando faltar a origem do dado, implementação de helper, configuração do ORM, procedure ou sink.
- Não considerar concatenação exclusiva de constantes como vulnerabilidade.
- Não considerar `PreparedStatement`, bind variable, ORM ou stored procedure automaticamente seguros. Verificar como o comando foi construído antes da parametrização.
- Não aceitar escaping, remoção de aspas, blacklist ou regex como defesa principal.
- Para valores, priorizar parâmetros vinculados. Para identificadores e palavras estruturais, exigir allowlist fechada.
- Não inventar números de linha. Se não estiverem disponíveis, identificar método e trecho.
- Diferenciar SQL Injection de validação de domínio, autorização, exposição em logs, erro de cardinalidade ou problema funcional.
- Não fornecer payload destrutivo nem instruções para comprometer banco real. Usar entradas inofensivas e ambientes de teste autorizados.

# Sources a rastrear

Considerar como potencialmente controláveis:

- parâmetros HTTP, GraphQL, RPC, mensageria, CLI e formulários;
- headers, cookies, path, query string e body;
- campos de arquivos, CSV, JSON, XML, planilhas e uploads;
- dados recebidos de APIs, filas, cache e bancos quando puderem conter conteúdo previamente controlado;
- argumentos de método público cuja origem não esteja comprovadamente restrita;
- filtros, paginação, ordenação, nomes de coluna/tabela/schema, operadores e fragmentos recebidos externamente.

# Sinks e padrões

Procurar execução direta e indireta por JDBC, JPA/Hibernate, Spring JDBC, jOOQ, MyBatis, ADO.NET, Entity Framework, Dapper, Python DB-API, SQLAlchemy, Django ORM, Node drivers/ORMs, PHP PDO/mysqli, Ruby ActiveRecord, Go database/sql, Rust SQL clients e equivalentes.

Inspecionar especialmente:

- concatenação, interpolação, templates, `format`, builders e joins usados no texto SQL;
- SQL nativo e métodos auxiliares que retornam cláusulas;
- `IN`, `LIKE`, `ORDER BY`, `GROUP BY`, `LIMIT/OFFSET`, nomes de tabelas/colunas, schema, direção `ASC/DESC` e operadores;
- parâmetros enviados após o valor já ter sido concatenado;
- APIs que aparentam parametrizar mas recebem o comando final pronto;
- procedures que montam SQL dinâmico internamente.

# Decisões de correção

## Valores

Substituir incorporação textual por placeholders e bind variables tipadas. Associar cada valor separadamente. Em listas `IN`, criar placeholders na quantidade correta ou usar mecanismo nativo seguro do framework.

## LIKE

Manter os curingas no valor parametrizado quando forem parte da pesquisa. Diferenciar curingas permitidos pelo negócio de alteração estrutural do SQL.

## Identificadores e palavras estruturais

Não usar placeholder para nome de coluna, tabela, schema, operador ou direção quando a tecnologia não suportar. Mapear uma chave externa para um fragmento interno constante por enum, switch ou allowlist fechada. Rejeitar valores desconhecidos.

## SQL dinâmico legítimo

Permitir montagem somente com fragmentos constantes e adicionar valores por bind. Explicar por que não há fluxo de dado externo para a estrutura SQL.

# Testes

Criar testes compatíveis com a stack identificada. Cobrir, no mínimo:

- valor normal, `null`, vazio e whitespace;
- aspas simples e duplas;
- comentários SQL e operadores booleanos tratados como dados;
- Unicode e entrada longa dentro dos limites aceitos;
- `%` e `_` em `LIKE`;
- listas vazias e múltiplos itens em `IN`;
- valores inválidos de ordenação/identificador rejeitados pela allowlist;
- comprovação de que o texto SQL conserva placeholders e a entrada chega ao mecanismo de bind;
- teste de integração em banco descartável quando mocks não comprovarem o comportamento do driver/ORM.

Não afirmar que um teste de mock prova a segurança do driver. Indicar quando H2 divergir do dialeto real e quando Testcontainers ou ambiente DB homologado for necessário.

# Uso do scanner incluído

Executar:

```bash
python scripts/scan_sql_injection.py <arquivo-ou-diretorio> --format markdown
```

Ou gerar JSON:

```bash
python scripts/scan_sql_injection.py <arquivo-ou-diretorio> --format json --output achados.json
```

O scanner identifica candidatos por heurística. Revisar manualmente todos os resultados e também procurar fluxos que a análise lexical não detecta.

# Referências internas

- Consultar `references/classificacao.md` para severidade, confiança e evidência mínima.
- Consultar `references/linguagens-frameworks.md` para padrões seguros e inseguros por tecnologia.
- Consultar `references/modelo-relatorio.md` para a saída obrigatória.