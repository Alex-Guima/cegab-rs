# Cross-check: MVP do Motor ETL

> Identificador da feature: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Auditor: `/solucao-auditoria` (somente leitura)
> Artefatos analisados: [`requisitos.md`](../requisitos.md), [`roadmap.md`](../roadmap.md), [`actions.md`](../actions.md)
> Apoio: `data-delta.md`, `interfaces/*.md`, `onboarding.md`, `_cegab_rs/sdd/*.md` e o código existente em `crates/`

## Resumo

| Severidade | Findings |
|------------|----------|
| CRITICAL | 0 |
| HIGH | 0 |
| MEDIUM | 7 |
| LOW | 6 |
| **Total** | **13** |

Veredito: nenhum bloqueador. Os findings MEDIUM devem ser revisados, mas nenhum deles impede o início do `/solucao-codificacao`.

## Findings

| ID | Severidade | Eixo | Descrição | Onde está |
|----|------------|------|-----------|-----------|
| A001 | MEDIUM | Cobertura | O cenário "Carga noturna dentro da meta" (menos de 4 h) depende de um benchmark manual. Nenhuma ação o executa: T038 só cria os artefatos. Com todas as ações `[X]`, o critério de pronto do roadmap (seção 10, "Benchmark da fase 7 registrado") ainda não estará cumprido | `requisitos.md` §7; `roadmap.md` §10; `actions.md` T038 |
| A002 | MEDIUM | Cobertura | Dois cenários Gherkin não têm teste automatizado nas ações nem passo no `onboarding.md`: "Saída em JSON para o agendador" (RF-21) e "Origem sem linhas". O roadmap §10 exige os 23 cenários cobertos por teste ou por passo do onboarding | `requisitos.md` §7; `actions.md` T025, T034; `onboarding.md` |
| A003 | MEDIUM | Consistência | 12 menções a `RF-xx` no `actions.md` não dizem a que documento pertencem (por exemplo, T012 "RF-02 a RF-07", T022 "RF-04 a RF-10", T028 "RF-01 a RF-04"). Elas apontam para os RFs das specs SDD, mas colidem com os IDs do `requisitos.md`: RF-02 do requisitos é "rejeitar campos desconhecidos", enquanto RF-02 da spec de transforms é "validar colunas do filter" | `actions.md` T012, T014, T015, T018, T019, T022 a T024, T028, T029, T032, T033 |
| A004 | MEDIUM | Consistência | O `roadmap.md` (§5) lista `crates/etl-config/Cargo.toml` como arquivo editado; o `actions.md` (notas e pré-condições) diz que ele não muda. A lista de arquivos que exigem autorização tem 16 itens no roadmap e 15 no actions | `roadmap.md` §5; `actions.md` Pré-condições e Notas |
| A005 | MEDIUM | Consistência | O campo `masking.secret_env`, que torna configurável o nome da variável do segredo, aparece em `interfaces/pipeline-yaml.md`, `data-delta.md` e T029. Mas não está no `requisitos.md` (premissa: variável fixa `ETL_MASK_SECRET`) nem na decisão D-14 do roadmap | `interfaces/pipeline-yaml.md` §1; `data-delta.md` §1; `roadmap.md` D-14; `actions.md` T029 |
| A006 | MEDIUM | Sanidade do actions | T008 define uma única tabela de fixture (`etl_e2e_orders`). Os testes de T034 rodam em paralelo dentro do mesmo binário (padrão do `cargo test`) e podem disputar a tabela e os diretórios de destino, gerando falhas intermitentes | `actions.md` T008, T034, T035 |
| A007 | MEDIUM | Coerência | O risco R-04 (conexão sem TLS) é classificado como impacto alto, por causa da LGPD, e probabilidade alta. A única ação ligada a ele é um aviso no README (T037). Não há aceite explícito do usuário no `requisitos.md`, que trata compliance só pelo mascaramento (RN-07) | `roadmap.md` R-04, premissa "sem TLS"; `actions.md` T037; `requisitos.md` §4 |
| A008 | LOW | Consistência | D-19 mapeia para código 3 o `EtlError::Source` levantado em `plan`. Em T033, a CLI chama `plan` na validação e o `Pipeline::run` chama `plan` de novo internamente. Uma falha de conexão nessa segunda chamada sai com código 1, não 3 | `roadmap.md` D-19; `actions.md` T033; `requisitos.md` RF-17 |
| A009 | LOW | Sanidade do actions | T005 (`[//]`) cria `predicate.rs` e `mask.rs`, que são os arquivos alvo de T011 e T016, também `[//]`. A dependência já serializa a ordem, então não há disputa real | `actions.md` T005, T011, T016 |
| A010 | LOW | Cobertura | O RNF "uso médio de CPU de pelo menos 70%" não tem passo de medição no `onboarding.md` §8 nem em T038. A saída de `/usr/bin/time -v`, já usada lá, traz o "Percent of CPU" | `requisitos.md` §6; `onboarding.md` §8; `actions.md` T038 |
| A011 | LOW | Consistência | O `requisitos.md` usa "área temporária"; o roadmap, as ações e os contratos usam `_staging`. O requisitos não liga os dois termos (já "bloco de escrita" e "row group" estão ligados no RF-12) | `requisitos.md` RF-11, RF-14; `interfaces/destino-parquet.md` |
| A012 | LOW | Cobertura | A decisão D-22 (estratégia de testes) não é citada por nenhuma ação, embora T020, T025, T030, T034 e T035 a cumpram. A D-01 é uma não mudança e não precisa de ação | `roadmap.md` D-01, D-22 |
| A013 | LOW | Coerência | Se uma das colunas obrigatórias (`cpf`, `email`, `telefone`) for `bytea`, T016 gera erro de configuração (binário não pode ser mascarado) e a RN-07 não permite excluí-la. A pipeline fica sem saída, exceto remover a coluna no `select`. Esse comportamento não está documentado para o usuário | `actions.md` T016; `data-delta.md` §3; `requisitos.md` RN-07 |

## Impacto e direção (MEDIUM)

Não há findings CRITICAL nem HIGH. Os MEDIUM estão detalhados abaixo, para facilitar a revisão.

- **A001:** a feature pode parecer concluída (todas as ações `[X]`) sem que a métrica principal do projeto tenha sido medida. Direção: aceitar o benchmark como passo humano fora do `actions.md`, registrando isso no roadmap, ou acrescentar uma ação de execução do benchmark em homologação. Edição manual do `roadmap.md` ou do `actions.md`.
- **A002:** dois cenários ficariam sem verificação. Direção: incluir em T034 um caso com `--format json`/`--log-format json` e um caso de query sem linhas, ou acrescentar os dois ao `onboarding.md`. Edição manual do `actions.md`.
- **A003:** quem executa uma ação pode procurar o critério de aceite no documento errado. Direção: qualificar cada menção (`sdd/<spec>.md` RF-xx ou `requisitos` RF-xx). Edição manual do `actions.md`.
- **A004:** a lista de autorização deve ser uma só. Direção: alinhar o `roadmap.md` §5 com o `actions.md`, que é o mais recente e foi verificado contra os manifestos. Edição manual.
- **A005:** é escopo novo, pequeno, sem decisão registrada. Direção: decidir se o nome da variável é configurável. Se for, levar ao requisitos via `/solucao-clarificar`; se não, remover `secret_env` dos contratos e de T029.
- **A006:** testes intermitentes na CI. Direção: a fixture de T008 deve gerar um nome de tabela e um diretório únicos por teste. Edição manual de T008 no `actions.md`.
- **A007:** um risco alto de LGPD aceito sem decisão explícita. Direção: registrar o aceite (ou não) do usuário via `/solucao-clarificar`; se não for aceito, TLS na fonte entra no escopo, como nova feature.

## Itens verificados que passaram

### Cobertura
- Os 26 RFs do `requisitos.md` (RF-01 a RF-26) têm implementação em pelo menos uma ação: RF-01 a RF-04 em T026 a T029; RF-05 em T021 e T032; RF-06 a RF-08 em T009, T010 e T022; RF-09 e RF-10 em T011 a T015; RF-11 a RF-14 em T017 a T019 e T023; RF-15 a RF-18 em T032, T033 e T035; RF-19 em T024; RF-20 em T027 e T033; RF-21 em T031 a T033; RF-22 em T017; RF-23 em T028; RF-24 a RF-26 em T016 e T029.
- As 8 regras de negócio (RN-01 a RN-08) estão refletidas em decisões do roadmap e em ações.
- As 23 decisões do roadmap: 21 são citadas por ações; D-01 (não mudança) e D-22 (estratégia de testes) estão cumpridas de fato (A012).
- 21 dos 23 cenários Gherkin estão cobertos por teste automatizado ou por passo do `onboarding.md` (exceções: A002; e A001 parcial).

### Consistência
- Todos os IDs citados existem: RN-01 a RN-08, RF-01 a RF-26, D-01 a D-23, R-01 a R-09, T001 a T038 e os ECs e RFs das specs citadas.
- Os 3 contratos de `interfaces/` (`pipeline-yaml`, `cli-etl`, `destino-parquet`) aparecem no `roadmap.md` §7.
- A fórmula do aviso de memória é a mesma no requisitos (cenário de RF-23: 6000 + 4 × 64 = 6256 MB), na spec de config e em T028.
- Os códigos de saída (0, 1, 2, 3, 130, 143) são iguais em requisitos RF-17, D-19, `interfaces/cli-etl.md` e T032/T033.
- A técnica de mascaramento (HMAC-SHA-256, hex de 64 caracteres, nulos preservados) é a mesma em RF-24, D-13, `data-delta.md` §3 e T016.

### Coerência com o legado (código existente)
- O cenário é greenfield: não há `dominio.md` nem `arquitetura.md` com regras 🟢 que possam ser contrariadas.
- Afirmações 🟢 do roadmap conferidas no código: `PostgresSource::new` não conecta; `Source::partitions` devolve no máximo `target`; `Partition::whole()` sem coluna de partição; `Sink::commit`/`abort` com padrão `Ok(())`; `ParquetSink.dir` é campo público; a fonte usa `NoTls` e `PREFETCH_BATCHES = 2`.
- APIs citadas existem nas versões do `Cargo.lock`: `set_max_row_group_row_count` e `set_max_row_group_bytes` (parquet 60.2.0), `and_kleene` e `or_kleene` (arrow-arith 60.2.0), `hmac` 0.13.0, `sha2` 0.11.0 e a feature `signal` do tokio 1.54.2.
- Nenhum código do workspace constrói `ExecConfig` ou `RunStats` com literal de struct, então os campos novos (data-delta §4) não quebram nada.

### Sanidade do actions
- As dependências apontam só para IDs existentes e sempre anteriores: não há ciclo.
- A maior cadeia confere com o resumo: 11 passos (T001 → T002 → T005 → T011 → T012 → T013 → T014 → T029 → T032 → T033 → T034).
- Nenhum arquivo alvo principal é compartilhado entre ações `[//]` (só o caso indireto de A009).
- 38 ações, todas com status `[ ]`, no formato reconhecido por `/solucao-enviar` e `/solucao-codificacao`.

## Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Auditoria gerada por `/solucao-auditoria` | solucao |
