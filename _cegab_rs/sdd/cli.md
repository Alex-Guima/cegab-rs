# Spec: Interface de linha de comando (cli)

> Selo 🟡 PLANEJADO em todos os itens. Spec forward derivada de `prd.md`; nada aqui foi extraído de código em produção.

**Versão:** 1.0
**Status:** Rascunho
**Autor:** solucao-spec-sdd
**Data:** 2026-12-19
**Reviewers:** Alex
**Crate:** `etl-cli` (binário `etl`)

---

## 1. Resumo

🟡 O binário `etl` é o ponto de contato do Engenheiro de Dados com o motor. `etl validate <arquivo>` confere o YAML e o schema de saída sem mover dados. `etl run <arquivo>` executa a pipeline, registra o progresso em logs e termina com um resumo e um código de saída previsível, para uso por um agendador (cron ou orquestrador).

---

## 2. Contexto e Motivação

**Problema:**
🟡 A persona hoje dispara scripts Python e só descobre pela manhã se a carga terminou. Ela precisa validar a pipeline antes de agendar, acompanhar a execução e permitir que o agendador saiba, pelo código de saída, se a carga deu certo.

**Evidências:**
🟡 `personas.md`, jornada: validar com `etl validate` (passo 2), agendar com `etl run` (passo 4), acompanhar progresso e memória (passo 5). `prd.md`, seção 9: critérios de aceite de `validate` e `run`.

**Por que agora:**
🟡 Os subcomandos existem em `crates/etl-cli/src/main.rs`, mas os dois são `todo!()`.

---

## 3. Goals (Objetivos)

- [ ] 🟡 G-01: `etl validate` detecta erros de YAML, de conexão e de schema em menos de 10 s, sem ler linhas de dados.
- [ ] 🟡 G-02: `etl run` retorna códigos de saída distintos para sucesso, erro de configuração, falha de execução e interrupção.
- [ ] 🟡 G-03: A saída padrão (stdout) traz só o resultado; os logs vão para stderr, em texto ou JSON.
- [ ] 🟡 G-04: Uma interrupção (Ctrl+C ou SIGTERM) não deixa o destino em estado inconsistente.

**Métricas de sucesso:**

| Métrica | Baseline atual | Target | Prazo |
|---------|---------------|--------|-------|
| 🟡 Tempo de `etl validate` com PostgreSQL acessível | não se aplica | < 10 s | 3 meses |
| 🟡 Interrupções que alteram a carga anterior no destino | não se aplica | 0 | 3 meses |
| 🟡 Tempo entre SIGTERM e o fim do processo | não se aplica | < 30 s | 3 meses |

---

## 4. Non-Goals (Fora do Escopo)

- 🟡 NG-01: Agendador embutido (`etl schedule`); o agendamento fica com cron ou um orquestrador externo.
- 🟡 NG-02: Interface gráfica ou painel web de acompanhamento.
- 🟡 NG-03: Barra de progresso interativa no terminal; o progresso sai em linhas de log.
- 🟡 NG-04: Subcomandos para gerar YAML (`etl init`) ou inspecionar arquivos Parquet.
- 🟡 NG-05: Execução de vários arquivos de pipeline em um único comando.

---

## 5. Usuários e Personas

**Usuário primário:** 🟡 O Engenheiro de Dados, que roda `etl validate` no terminal e configura `etl run` no agendador.

**Usuário secundário:** 🟡 O agendador (cron ou orquestrador), que interpreta o código de saída e coleta stdout e stderr.

**Jornada atual (sem a feature):**
1. 🟡 O engenheiro agenda `python carga.py` no cron.
2. 🟡 Pela manhã, procura no log se a carga terminou ou morreu por falta de memória.

**Jornada futura (com a feature):**
1. 🟡 O engenheiro roda `etl validate orders.yaml` e vê o schema de saída.
2. 🟡 Agenda `etl run orders.yaml` no cron.
3. 🟡 Pela manhã, o código de saída 0 e o resumo confirmam a carga, com duração e pico de memória.

---

## 6. Requisitos Funcionais

### 6.1 Requisitos Principais

🟡 **Códigos de saída:**

| Código | Significado |
|---|---|
| 🟡 0 | Sucesso |
| 🟡 1 | Falha de execução (fonte, transform, sink ou runtime) |
| 🟡 2 | Erro de uso ou de configuração (argumentos, YAML, validação, schema) |
| 🟡 3 | Falha ao conectar à fonte |
| 🟡 130 | Interrompido por SIGINT (Ctrl+C) |
| 🟡 143 | Interrompido por SIGTERM |

| ID | Requisito | Prioridade | Critério de Aceite |
|----|-----------|-----------|-------------------|
| RF-01 | 🟡 O sistema deve, em `etl validate <arquivo>`, carregar o YAML (`from_file`), montar a pipeline (`build`) e chamar `plan`, sem ler linhas de dados. | Must | 🟡 Com uma query sobre 1 bilhão de linhas, `validate` termina em < 10 s. |
| RF-02 | 🟡 O sistema deve, quando a validação passar, imprimir em stdout o nome da pipeline, o resumo de execução (parallelism, limite de memória, coluna de partição) e o schema de saída (coluna, tipo Arrow, nulável), e sair com código 0. | Must | 🟡 Para `examples/pipeline.yaml`, stdout lista `id`, `customer_id`, `total` e `created_at` com seus tipos. |
| RF-03 | 🟡 O sistema deve, em `validate`, exibir os avisos de configuração (por exemplo, o de memória acima de 6 GB) em stderr, sem alterar o código de saída. | Should | 🟡 YAML com aviso sai com código 0 e o aviso aparece em stderr. |
| RF-04 | 🟡 O sistema deve, em `etl run <arquivo>`, validar como em RF-01, executar `pipeline.run()` e, no sucesso, imprimir em stdout o resumo com partições, linhas lidas, linhas gravadas, duração e pico de memória, saindo com código 0. | Must | 🟡 Execução de teste imprime `rows_written` igual ao número de linhas no Parquet. |
| RF-05 | 🟡 O sistema deve sair com o código da tabela correspondente ao tipo de erro, imprimindo em stderr uma linha `erro: <mensagem>`. | Must | 🟡 YAML inválido sai com 2; PostgreSQL desligado sai com 3; disco cheio no meio da carga sai com 1. |
| RF-06 | 🟡 O sistema deve, ao receber SIGINT ou SIGTERM durante `run`, cancelar a pipeline, chamar `sink.abort()` e sair com 130 ou 143. | Must | 🟡 SIGTERM no meio da carga: o processo termina em < 30 s, `_staging` é removido e a carga anterior continua intacta. |
| RF-07 | 🟡 O sistema deve, ao receber um segundo sinal durante o encerramento, sair de imediato com o mesmo código. | Should | 🟡 Dois Ctrl+C seguidos encerram o processo em < 1 s. |
| RF-08 | 🟡 O sistema deve enviar os logs para stderr, com nível controlado por `RUST_LOG` (padrão `info`) e formato escolhido por `--log-format text` (padrão) ou `--log-format json`. | Must | 🟡 Com `--log-format json`, cada linha de stderr é um objeto JSON válido. |
| RF-09 | 🟡 O sistema deve aceitar `--quiet` em `run`, suprimindo os logs de nível `info` e mantendo `warn`, `error` e o resumo final. | Could | 🟡 Com `--quiet`, stderr não contém os logs de progresso. |
| RF-10 | 🟡 O sistema deve oferecer `--format json` em `validate` e `run`, imprimindo em stdout o resultado como um único objeto JSON. | Should | 🟡 `etl run --format json` imprime um JSON com `partitions`, `rows_read`, `rows_written`, `elapsed_secs` e `peak_memory_bytes`. |
| RF-11 | 🟡 O sistema deve registrar no log de início o caminho absoluto do YAML, o nome da pipeline e a versão do `etl`. | Must | 🟡 A primeira linha de log de `run` contém o caminho, o nome e a versão. |

### 6.2 Fluxo Principal (Happy Path)

1. 🟡 O engenheiro executa `etl validate orders.yaml`.
2. 🟡 O sistema carrega o YAML, monta a pipeline, consulta o schema no PostgreSQL e imprime o schema de saída; sai com código 0.
3. 🟡 O cron executa `etl run /etc/etl/orders.yaml` às 22 h.
4. 🟡 O sistema registra o log de início, os logs de progresso a cada 30 s e os de fim de partição.
5. 🟡 O sistema imprime o resumo final em stdout e sai com código 0.
6. 🟡 Resultado: pela manhã, o engenheiro vê o código 0, a duração e o pico de memória no log do agendador.

### 6.3 Fluxos Alternativos

**Fluxo Alternativo A, YAML com erro:**
1. 🟡 `etl validate` encontra campos inválidos.
2. 🟡 O sistema imprime em stderr uma linha por problema (formato da spec `config-yaml`) e sai com código 2.

**Fluxo Alternativo B, interrupção pelo agendador:**
1. 🟡 O orquestrador envia SIGTERM por timeout.
2. 🟡 O sistema cancela, chama `sink.abort()`, registra `execução interrompida por SIGTERM` e sai com 143.

---

## 7. Requisitos Não-Funcionais

| ID | Requisito | Valor alvo | Observação |
|----|-----------|-----------|------------|
| RNF-01 | 🟡 Tempo de inicialização | < 100 ms até o primeiro log | 🟡 Sem contar a conexão ao PostgreSQL. |
| RNF-02 | 🟡 Portabilidade | Linux x86_64 e aarch64 | 🟡 Binário único, sem runtime externo (sem Python nem JVM). |
| RNF-03 | 🟡 Encerramento | < 30 s após SIGTERM | 🟡 RF-06. |
| RNF-04 | 🟡 Segurança | 0 senhas em stdout e stderr | 🟡 Reaproveita o mascaramento da spec `config-yaml`. |

---

## 8. Design e Interface

**Componentes afetados:** 🟡 `crates/etl-cli/src/main.rs` (enum `Command` existente: `Run` e `Validate`).

**Comportamento esperado:**

```
etl validate <arquivo> --format text|json --log-format text|json
etl run      <arquivo> --format text|json --log-format text|json --quiet
etl --version
etl --help
```

🟡 Exemplo de stdout de `etl validate examples/pipeline.yaml`:

```
pipeline: orders_daily
execução: parallelism=8, memory_limit=1024 MB, partição por id
schema de saída:
  id           Int64                  não nulo
  customer_id  Int64                  nulo
  total        Decimal128(12, 2)      nulo
  created_at   Timestamp(µs, UTC)     nulo
ok
```

🟡 Exemplo de stdout de `etl run` no sucesso:

```
pipeline orders_daily concluída em 3h12m05s
partições: 32 | linhas lidas: 812345678 | linhas gravadas: 401234567
pico de memória do pool: 2981 MB de 3072 MB
```

**Estados da UI:**
- 🟡 Estado vazio: fonte sem linhas; `run` sai com 0 e o resumo mostra `linhas lidas: 0`.
- 🟡 Estado de carregamento: logs de progresso em stderr, a cada `progress_interval_secs`.
- 🟡 Estado de erro: `erro: <mensagem>` em stderr e código de saída da tabela 6.1.
- 🟡 Estado de sucesso: resumo em stdout e código 0.

---

## 9. Modelo de Dados

🟡 A CLI não persiste dados. Objeto JSON de `--format json` em `run`:

```
RunReport {
  pipeline: string
  status: "ok" | "error" | "interrupted"
  partitions: number
  rows_read: number
  rows_written: number
  elapsed_secs: number
  peak_memory_bytes: number
  error: string | null
}
```

**Migrações necessárias:** 🟡 Não.

---

## 10. Integrações e Dependências

| Dependência | Tipo | Impacto se indisponível |
|-------------|------|------------------------|
| 🟡 `config-yaml` | Obrigatória | 🟡 Carrega e monta a pipeline. |
| 🟡 `runtime-execucao` | Obrigatória | 🟡 Executa `plan` e `run`. |
| 🟡 `clap`, `tracing-subscriber` (com formato JSON), `tokio` (feature `signal`) | Obrigatória | 🟡 `clap` e `tracing-subscriber` já estão declaradas; a feature `signal` do tokio e a feature `json` do `tracing-subscriber` precisam ser acrescentadas. |
| 🟡 Agendador (cron ou orquestrador) | Externa | 🟡 Pendência do PRD; a CLI só exige que ele leia o código de saída. |

---

## 11. Edge Cases e Tratamento de Erros

| Cenário | Trigger | Comportamento esperado |
|---------|---------|----------------------|
| 🟡 EC-01: Arquivo de pipeline inexistente | `etl run nao-existe.yaml` | 🟡 `erro: não foi possível ler nao-existe.yaml: arquivo não encontrado`; código 2. |
| 🟡 EC-02: PostgreSQL indisponível ou timeout de conexão | Falha de conexão em `plan` | 🟡 `erro: fonte 'postgres': <causa>` com a URL mascarada; código 3. |
| 🟡 EC-03: Falha durante a carga | Erro de partição | 🟡 `erro: partição N: <causa>`; `sink.abort()` já executado pelo runtime; código 1. |
| 🟡 EC-04: Argumento inválido | `etl run` sem arquivo, ou opção desconhecida | 🟡 Mensagem de uso do `clap` em stderr; código 2. |
| 🟡 EC-05: Falha no abort durante a interrupção | `sink.abort()` retorna erro após SIGTERM | 🟡 Log `error` com a causa; o código de saída continua 143. |
| 🟡 EC-06: stdout fechado | Pipe de saída encerrado (`etl run x | head -1`) | 🟡 Erro de escrita ignorado sem pânico; o código de saída reflete o resultado da carga. |

---

## 12. Segurança e Privacidade

- 🟡 **Autenticação:** credenciais via variáveis de ambiente do processo (spec `config-yaml`).
- 🟡 **Autorização:** a CLI roda com as permissões do usuário do sistema operacional.
- 🟡 **Dados sensíveis:** nenhuma senha em stdout ou stderr (RNF-04); os logs não contêm valores de linhas.
- 🟡 **Auditoria:** log de início (caminho, nome, versão) e de fim (resultado, duração, linhas).

---

## 13. Plano de Rollout

- 🟡 **Estratégia:** publicar o binário `etl` na máquina da carga e agendá-lo em paralelo ao script pandas por 3 noites.
- 🟡 **Como reverter (rollback):** remover a entrada do `etl run` no agendador e manter a do pandas.
- 🟡 **Monitoramento pós-deploy:** código de saída e duração de cada execução no histórico do agendador.

---

## 14. Open Questions

| # | Pergunta | Impacto | Dono | Prazo |
|---|---------|---------|------|-------|
| OQ-01 | 🟡 ⚠️ ABERTO: qual agendador vai disparar a carga (cron, Airflow, outro)? Ele define o formato de log preferido (pendência do PRD). | Médio | Alex | antes do `solucao-plano` |
| OQ-02 | 🟡 ⚠️ ABERTO: `etl run` deve aceitar `--set campo=valor` para sobrescrever campos do YAML (por exemplo, `memory_limit_mb`) sem editar o arquivo? | Baixo | Alex | depois do MVP |

---

## 15. Decisões Tomadas (Decision Log)

| Decisão | Alternativas consideradas | Racional |
|---------|--------------------------|---------|
| 🟡 Código 3 separado para falha de conexão | Usar 1 para tudo | 🟡 Permite ao agendador repetir só quando o banco estava fora. |
| 🟡 Resultado em stdout, logs em stderr | Tudo em stdout | 🟡 Facilita redirecionar e interpretar o resultado no agendador. |
| 🟡 `validate` consulta o banco | Validar só o YAML | 🟡 Erros de coluna e tipo do filter e do select dependem do schema real da query. |
| 🟡 Códigos 130 e 143 nas interrupções | Código 1 | 🟡 Convenção do shell (128 mais o número do sinal). |

---

## Apêndice

### Referências
- 🟡 `_cegab_rs/prd.md`, seção 9; `_cegab_rs/personas.md`, jornada.
- 🟡 `crates/etl-cli/src/main.rs` e `crates/etl-cli/Cargo.toml`.

### Histórico de Revisões
| Versão | Data | Autor | Mudanças |
|--------|------|-------|---------|
| 1.0 | 2026-12-19 | solucao-spec-sdd | Criação inicial |

---

## Relatório de avaliação

🟡 **Score total:** 100.0/100 (⭐ Excelente — Pronta para implementação)
🟡 **Iterações:** 1 (100 na primeira avaliação)
🟡 **Avaliado por:** `scripts/spec_scorer.py` em 2026-12-19T15:41:11-03:00

| Dimensão | Score | Contribuição |
|---|---|---|
| Completude | 100% | 30.0 |
| Testabilidade | 100% | 25.0 |
| Clareza | 100% | 20.0 |
| Escopo | 100% | 15.0 |
| Edge Cases | 100% | 10.0 |

**Gaps críticos:**
- Nenhum.

**Sugestões do scorer:**
- Nenhuma do scorer automático.

**Observação de revisão:** 🟡 o scorer mede a estrutura da spec, não o mérito técnico. Há 2 questão(ões) em aberto (seção 14) que precisam de decisão humana antes do `solucao-plano`.

---
Gerado por solucao-spec-sdd em 2026-12-19T15:41:11-03:00
Fonte: prd.md
