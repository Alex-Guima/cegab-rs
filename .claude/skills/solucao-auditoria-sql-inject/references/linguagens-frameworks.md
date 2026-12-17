# Guia por linguagem e framework

## Java

### Revisar
- `Statement.execute*`, `Connection.prepareStatement`, `CallableStatement`.
- `EntityManager.createNativeQuery/createQuery`, Hibernate `Session`.
- Spring `JdbcTemplate`, `NamedParameterJdbcTemplate`.
- MyBatis `${}` versus `#{}`.
- jOOQ plain SQL templates.

### Regra
`PreparedStatement` é seguro somente quando o valor entra por placeholder. Preparar um SQL já concatenado permanece vulnerável.

## C# / .NET

### Revisar
- `SqlCommand`, `DbCommand`, `ExecuteReader/Scalar/NonQuery`.
- EF Core `FromSqlRaw`, `ExecuteSqlRaw`, interpolated variants.
- Dapper `Query/Execute`.

### Regra
Objetos anônimos de parâmetros e `DbParameter` são preferíveis. Interpolação passada para API raw exige atenção; APIs explicitamente interpolated podem parametrizar, mas devem ser verificadas pela assinatura concreta.

## Python

### Revisar
- DB-API `cursor.execute/executemany`.
- f-strings, `%`, `.format()` e concatenação.
- SQLAlchemy `text`, `execute`, literal SQL.
- Django `.raw()`, `.extra()` e `RawSQL`.

### Regra
Usar o estilo de placeholder do driver e passar valores separadamente. Nunca adicionar aspas manualmente ao placeholder.

## JavaScript / TypeScript

### Revisar
- drivers `pg`, `mysql2`, `mssql`, `sqlite`.
- template literals e concatenação.
- Sequelize `literal/query`, TypeORM `query`, Prisma raw APIs, Knex raw.

### Regra
Distinguir APIs raw seguras das variantes explicitamente unsafe. Verificar arrays, identificadores e fragmentos montados por template.

## PHP

### Revisar
- PDO `query/exec/prepare`.
- mysqli `query/prepare`.
- Laravel `DB::raw`, `whereRaw`, `orderByRaw`.

### Regra
Usar prepared statements reais e bind. Confirmar configurações relevantes do driver quando emulação puder alterar o comportamento esperado.

## Go

### Revisar
- `database/sql` `Query`, `Exec`, `Prepare`.
- `fmt.Sprintf` e concatenação.
- ORMs e builders com SQL raw.

### Regra
Usar placeholders próprios do driver e argumentos separados. Não reutilizar convenções `$1` e `?` sem considerar o banco.

## Ruby

### Revisar
- ActiveRecord `find_by_sql`, `where`, `order`, `joins` e SQL literal.
- interpolação `#{}`.

### Regra
Usar bind/sanitization APIs apropriadas. `order` e identificadores dinâmicos exigem allowlist.

## C/C++ e código legado

### Revisar
- `sprintf/snprintf`, buffers e APIs ODBC/CLI.
- SQL embutido, cursores e comandos montados por string.
- COBOL/DB2 dynamic SQL com `EXEC SQL PREPARE/EXECUTE`.

### Regra
Host variables protegem valores estáticos; dynamic SQL montado textualmente exige rastreamento completo. SQL Injection pode coexistir com overflow e truncamento, mas classificar separadamente.

## Bancos e procedures

- DB2, Oracle, SQL Server, PostgreSQL, MySQL/MariaDB e SQLite têm dialetos e mecanismos diferentes.
- Stored procedure não é automaticamente segura. Abrir o corpo quando ela usa SQL dinâmico.
- Parâmetros de procedure protegem valores apenas se não forem concatenados em `EXECUTE IMMEDIATE`, `sp_executesql` mal utilizado ou equivalente.

## Partes estruturais

Para `ORDER BY`, coluna, tabela, schema, direção, operador e palavras-chave, mapear valores externos para constantes internas:

```text
entrada "nome" -> constante "NOME"
entrada "data" -> constante "DT_CADASTRO"
outro valor -> rejeitar
```

Não validar por substring, prefixo permissivo ou blacklist.