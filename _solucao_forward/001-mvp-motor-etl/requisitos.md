# Requirements: MVP do Motor ETL

> Identificador: `001-mvp-motor-etl`
> Data: `2026-12-19`
> Pasta da extração solucao: `_cegab_rs/` (cenário greenfield: PRD e specs SDD gerados por `/solucao-novo`)
> Confidência: 🟢 CONFIRMADO, 🟡 INFERIDO, 🔴 LACUNA / DÚVIDA

## 1. Resumo executivo

O MVP (produto mínimo viável) do Motor ETL (extração, transformação e carga) permite ao Engenheiro de Dados declarar uma carga noturna em um arquivo YAML, validá-la e executá-la pela interface de linha de comando (CLI), lendo tabelas grandes do PostgreSQL e gravando arquivos Parquet. A carga roda em partições paralelas sob um teto de memória configurado, que nunca é ultrapassado, e entrega ao destino só cargas completas. O MVP substitui os scripts Python que carregam tudo em memória, levam até 42 horas e estouram a RAM. A meta é concluir a carga de referência em menos de 4 horas, em uma máquina de até 6 GB e 4 vCPUs.

## 2. Contexto a partir do legado

Cenário greenfield: não há extração de sistema legado. A ancoragem é feita no PRD, nas personas, na ideação e nas specs SDD em `_cegab_rs/`. Os contratos que já existem no código do repositório também servem de base: a fonte PostgreSQL funciona e os demais componentes só têm assinaturas.

| Fonte | Trecho relevante | Confidência |
|-------|------------------|-------------|
| `_cegab_rs/ideation.md#problema` | Cargas noturnas de tabelas grandes estouram a memória e chegam a 42 h | 🟡 |
| `_cegab_rs/ideation.md#métricas-de-sucesso` | Carga em menos de 4 h; uso de memória nunca acima do limite do pool | 🟡 |
| `_cegab_rs/ideation.md#premissas-a-validar` | O gargalo está no processamento, não no PostgreSQL | 🟡 |
| `_cegab_rs/personas.md#persona-1-engenheiro-de-dados` | Persona avançada em SQL e Python; jornada de 7 passos, do YAML à entrega | 🟡 |
| `_cegab_rs/prd.md#4-escopo-in` | Escopo do MVP: runtime, pool, filter/select, Parquet, YAML, CLI, observabilidade | 🟡 |
| `_cegab_rs/prd.md#5-não-objetivos-out` | Streaming, outras fontes, outros transforms e outros sinks ficam depois do MVP, sem descarte | 🟡 |
| `_cegab_rs/prd.md#6-restrições` | Máquina-alvo com até 6 GB de RAM e 4 vCPUs; mínimo de dependências externas | 🟡 |
| `_cegab_rs/sdd/pool-memoria.md` | Orçamento global de bytes, espera FIFO, erro imediato para pedido acima do limite | 🟡 |
| `_cegab_rs/sdd/runtime-execucao.md` | Partições paralelas, canal limitado, tudo ou nada no sink, logs de progresso | 🟡 |
| `_cegab_rs/sdd/transforms-filter-select.md` | Gramática do predicado, lógica de nulos do SQL, select sem cópia de dados | 🟡 |
| `_cegab_rs/sdd/sink-parquet.md` | Staging, commit com marcador `_SUCCESS`, abort sem tocar na carga anterior | 🟡 |
| `_cegab_rs/sdd/config-yaml.md` | Formato do arquivo, padrões, expansão de variáveis, mascaramento de senha | 🟡 |
| `_cegab_rs/sdd/cli.md` | `etl validate`, `etl run`, códigos de saída, tratamento de sinais | 🟡 |
| `crates/etl-sources/src/postgres/mod.rs` (código existente) | A fonte PostgreSQL entrega schema, partições por faixa de chave inteira e batches | 🟢 |
| `crates/etl-core/src/*.rs` (código existente) | Contratos `Source`, `Transform`, `Sink`/`SinkWriter`, `MemoryPool`, `Pipeline` | 🟢 |

## 3. Personas e cenários de uso

| Persona | Objetivo | Cenário-chave |
|---------|----------|---------------|
| Engenheiro de Dados (`_cegab_rs/personas.md`) | Entregar dados atualizados à área de negócio sem levar dias | Escreve o YAML, roda `etl validate`, agenda `etl run` para a noite e, de manhã, encontra a carga concluída e o resumo de linhas, duração e memória |
| Agendador da carga noturna (ator técnico) | Saber se a carga deu certo | Dispara `etl run` às 22 h e decide o que fazer pelo código de saída |
| Área de negócio (consumidora indireta) | Ler dados completos e atuais | Abre a pasta Parquet depois de ver o marcador de carga completa |

Frequência: 🟡 uma carga noturna por pipeline, todos os dias.

## 4. Regras de negócio novas ou alteradas

1. **RN-01:** O total de memória reservado para dados em trânsito nunca ultrapassa o limite configurado na pipeline. Quando o limite é atingido, a leitura da origem espera até haver espaço. 🟡
   - Origem: `_cegab_rs/ideation.md#métricas-de-sucesso`, `_cegab_rs/sdd/pool-memoria.md` (RF-02 a RF-05)
   - Tipo: nova
2. **RN-02:** Uma carga é tudo ou nada: o destino só recebe a carga nova se todas as partições terminarem com sucesso. Em qualquer falha ou interrupção, a carga anterior continua no destino, sem alteração. 🟡
   - Origem: `_cegab_rs/sdd/runtime-execucao.md` (RF-10, RF-11), `_cegab_rs/sdd/sink-parquet.md` (RF-06, RF-08)
   - Tipo: nova
3. **RN-03:** Cada carga bem-sucedida substitui por completo a anterior no destino (sem acréscimo) e termina com um marcador de carga completa, que registra pipeline, horário, arquivos e linhas. 🟡
   - Origem: `_cegab_rs/sdd/sink-parquet.md` (RF-06, RF-07)
   - Tipo: nova
4. **RN-04:** Erros de configuração (campo desconhecido, valor fora da faixa, coluna inexistente, tipo incompatível) são detectados antes de qualquer linha ser lida da origem. 🟡
   - Origem: `_cegab_rs/sdd/config-yaml.md` (RF-03, RF-04), `_cegab_rs/sdd/transforms-filter-select.md` (RF-02, RF-11)
   - Tipo: nova
5. **RN-05:** Comparações com valor nulo no filtro seguem a semântica do SQL: a linha é descartada quando o resultado final é nulo. 🟡
   - Origem: `_cegab_rs/sdd/transforms-filter-select.md` (RF-08)
   - Tipo: nova
6. **RN-06:** Credenciais da origem vêm de variáveis de ambiente e nunca aparecem em logs, saídas ou mensagens de erro. 🟡
   - Origem: `_cegab_rs/sdd/config-yaml.md` (RF-05, RF-10)
   - Tipo: nova
7. **RN-07:** Colunas com dados pessoais sujeitos à LGPD não podem chegar ao destino em claro: devem ser removidas da saída ou mascaradas de forma irreversível antes da escrita. As colunas `cpf`, `email` e `telefone` são sempre mascaradas quando presentes na saída, mesmo sem declaração no YAML; o YAML de cada pipeline pode acrescentar outras colunas, sem poder retirar essas três. 🟡
   - Origem: Esclarecimentos, sessão 2026-12-19 (Q3, Q6, Q7)
   - Tipo: nova
8. **RN-08:** Uma carga que falha é reexecutada por inteiro no MVP; a retomada a partir das partições concluídas é a primeira evolução prevista para depois do MVP. 🟡
   - Origem: Esclarecimentos, sessão 2026-12-19 (Q2); `_cegab_rs/sdd/runtime-execucao.md` NG-01
   - Tipo: nova

## 5. Requisitos Funcionais

Os critérios detalhados de cada requisito estão nas specs SDD citadas. Esta tabela fixa o escopo da feature.

| ID | Requisito | Prioridade | Critério de aceite | Confidência |
|----|-----------|------------|--------------------|-------------|
| RF-01 | O sistema deve ler um arquivo de pipeline no formato de `examples/pipeline.yaml`, aplicando os padrões dos campos opcionais | Must | `examples/pipeline.yaml` é aceito sem alterações (`sdd/config-yaml.md` RF-01, RF-02) | 🟡 |
| RF-02 | O sistema deve rejeitar campos desconhecidos, tipos errados e valores fora da faixa, informando arquivo, linha e campo | Must | `memory_limit_mb: 0` gera erro com o campo, o valor e a faixa válida (`sdd/config-yaml.md` RF-03, RF-04) | 🟡 |
| RF-03 | O sistema deve substituir `${VAR}` pelo valor da variável de ambiente e falhar, citando a variável, quando ela não existir | Must | Sem `ORDERS_DB_URL` definida, o erro cita a variável e `source.url` (`sdd/config-yaml.md` RF-05, RF-06) | 🟡 |
| RF-04 | O sistema deve resolver o caminho de destino em relação ao diretório do arquivo de pipeline | Must | `path: out/orders` em `/etc/etl/orders.yaml` grava em `/etc/etl/out/orders` (`sdd/config-yaml.md` RF-08) | 🟡 |
| RF-05 | O sistema deve resolver o schema de saída da pipeline sem ler linhas de dados | Must | A validação de uma query sobre 1 bilhão de linhas termina em menos de 10 s (`sdd/runtime-execucao.md` RF-02; `sdd/cli.md` RF-01) | 🟡 |
| RF-06 | O sistema deve processar a origem em partições, com no máximo `parallelism` partições ao mesmo tempo | Must | Com 16 partições e `parallelism: 4`, nunca há mais de 4 ativas (`sdd/runtime-execucao.md` RF-04) | 🟡 |
| RF-07 | O sistema deve limitar a memória de dados em trânsito ao valor de `memory_limit_mb`, fazendo a leitura esperar quando o limite estiver cheio | Must | Em teste com limite de 10 MB, o pico registrado não passa de 10 MB (RN-01; `sdd/pool-memoria.md` RF-02, RF-03; `sdd/runtime-execucao.md` RF-06) | 🟡 |
| RF-08 | O sistema deve falhar de imediato, com orientação para reduzir `batch_size` ou aumentar o limite, quando um único bloco de dados for maior que o limite de memória | Must | Bloco acima do limite gera erro com os dois valores, sem travar (`sdd/pool-memoria.md` RF-05) | 🟡 |
| RF-09 | O sistema deve filtrar linhas por um predicado com comparações, `AND`, `OR`, `NOT`, parênteses e `IS [NOT] NULL` | Must | `amount > 100` mantém só as linhas com valor acima de 100 (`sdd/transforms-filter-select.md` RF-01 a RF-09) | 🟡 |
| RF-10 | O sistema deve manter, reordenar e renomear colunas (`origem as destino`) sem copiar os dados | Must | `amount as total` gera a coluna `total` com os dados de `amount` (`sdd/transforms-filter-select.md` RF-10 a RF-14) | 🟡 |
| RF-11 | O sistema deve gravar um arquivo Parquet por partição, em área temporária, preservando os tipos da origem (decimais e datas com fuso incluídos) | Must | Coluna `numeric(12,2)` volta como decimal(12,2) na leitura do arquivo (`sdd/sink-parquet.md` RF-02, RF-10) | 🟡 |
| RF-12 | O sistema deve limitar o tamanho em memória de cada bloco de escrita (row group) a `max_row_group_mb` e `max_row_group_rows` | Must | Com 1000 linhas por bloco e 2500 linhas gravadas, o arquivo tem 3 blocos (`sdd/sink-parquet.md` RF-03) | 🟡 |
| RF-13 | O sistema deve, no sucesso, substituir a carga anterior no destino e criar o marcador `_SUCCESS` por último | Must | Depois do commit, o destino tem só os arquivos novos e o `_SUCCESS` (RN-03; `sdd/sink-parquet.md` RF-06, RF-07) | 🟡 |
| RF-14 | O sistema deve, em qualquer falha ou interrupção, descartar a área temporária sem alterar a carga anterior | Must | Depois da falha, o destino é idêntico, byte a byte, ao de antes da execução (RN-02; `sdd/sink-parquet.md` RF-08; `sdd/runtime-execucao.md` RF-11) | 🟡 |
| RF-15 | O sistema deve oferecer `etl validate <arquivo>`, que imprime o schema de saída e o resumo da execução sem mover dados | Must | Para `examples/pipeline.yaml`, a saída lista as colunas `id`, `customer_id`, `total` e `created_at` com os tipos (`sdd/cli.md` RF-01, RF-02) | 🟡 |
| RF-16 | O sistema deve oferecer `etl run <arquivo>`, que executa a carga e imprime partições, linhas lidas, linhas gravadas, duração e pico de memória | Must | `rows_written` impresso é igual ao número de linhas nos arquivos (`sdd/cli.md` RF-04) | 🟡 |
| RF-17 | O sistema deve sair com códigos distintos: 0 sucesso, 1 falha de execução, 2 erro de configuração, 3 falha de conexão, 130/143 interrupção | Must | YAML inválido sai com 2; banco desligado sai com 3 (`sdd/cli.md` RF-05) | 🟡 |
| RF-18 | O sistema deve, ao receber SIGINT ou SIGTERM, cancelar a carga, descartar a área temporária e encerrar em menos de 30 s | Must | SIGTERM no meio da carga: o processo termina em menos de 30 s, com a carga anterior intacta (`sdd/cli.md` RF-06) | 🟡 |
| RF-19 | O sistema deve registrar logs de início, de fim de cada partição, de fim de execução e de progresso a cada 30 s (configurável), com linhas e memória usada, o limite e o pico | Must | Carga de teste com 4 partições gera 1 log de início, 4 de partição e 1 de fim (`sdd/runtime-execucao.md` RF-13, RF-14) | 🟡 |
| RF-20 | O sistema deve mascarar a senha da URL de conexão em toda saída | Must | Nenhuma linha de stdout ou stderr contém a senha configurada (RN-06; `sdd/config-yaml.md` RF-10) | 🟡 |
| RF-21 | O sistema deve oferecer logs e resultado em JSON (`--log-format json`, `--format json`) | Should | Com `--log-format json`, cada linha de stderr é um JSON válido (`sdd/cli.md` RF-08, RF-10) | 🟡 |
| RF-22 | O sistema deve recusar uma segunda execução simultânea sobre o mesmo destino | Should | A segunda execução falha citando o processo que ocupa o destino (`sdd/sink-parquet.md` EC-07) | 🟡 |
| RF-23 | O sistema deve avisar quando o limite de memória somado aos blocos de escrita passar de 6144 MB | Could | `memory_limit_mb: 6000` com `parallelism: 4` gera aviso com o total estimado (`sdd/config-yaml.md` RF-12) | 🟡 |
| RF-24 | O sistema deve substituir, antes da escrita, cada valor não nulo das colunas mascaradas pelo HMAC-SHA-256 do valor, calculado com um segredo lido de variável de ambiente e gravado como texto hexadecimal de 64 caracteres; valores nulos continuam nulos e o nome da coluna é preservado | Must | Coluna `cpf` mascarada: nenhum valor original aparece nos arquivos de destino; o mesmo `cpf` de origem gera sempre o mesmo valor mascarado com o mesmo segredo; nulos continuam nulos (RN-07) | 🟡 |
| RF-25 | O sistema deve mascarar sempre as colunas `cpf`, `email` e `telefone` presentes na saída, além das declaradas no YAML da pipeline, e recusar um YAML que tente excluí-las do mascaramento | Must | Pipeline sem declaração de mascaramento e com `email` no `select`: o destino recebe `email` mascarado (RN-07) | 🟡 |
| RF-26 | O sistema deve falhar na validação, com código 2 e sem ler dados, quando houver colunas a mascarar e o segredo não estiver definido ou tiver menos de 32 caracteres | Must | Sem a variável do segredo, `etl validate` cita a variável e o código de saída é 2 (RN-06, RN-07) | 🟡 |

## 6. Requisitos Não Funcionais

| Tipo | Requisito | Evidência ou justificativa | Confidência |
|------|-----------|----------------------------|-------------|
| Desempenho | A carga de referência, de 100 milhões a 1 bilhão de linhas (50 a 500 GB), termina em menos de 4 h na máquina-alvo (até 6 GB e 4 vCPUs) | Meta de `_cegab_rs/ideation.md#métricas-de-sucesso`; porte da carga definido nos Esclarecimentos (Q1) | 🟡 |
| Desempenho | Vazão de ponta a ponta de pelo menos 70 mil linhas/s e 35 MB/s, sustentada durante toda a carga | Derivado do limite superior da carga de referência: 1 bilhão de linhas ou 500 GB em 4 h (14.400 s) | 🟡 |
| Desempenho | Uso médio de CPU de pelo menos 70% durante a carga | `_cegab_rs/sdd/runtime-execucao.md#3-goals-objetivos` | 🟡 |
| Memória | Pico de memória do processo de até 6 GB; pico do pool menor ou igual ao limite configurado | `_cegab_rs/prd.md#6-restrições`; `_cegab_rs/sdd/pool-memoria.md` | 🟡 |
| Segurança | Nenhuma senha em logs, saídas ou erros | RN-06 | 🟡 |
| Observabilidade | Log de progresso a cada 30 s por padrão; resumo final com linhas, duração e pico de memória | Passo 5 da jornada em `_cegab_rs/personas.md` | 🟡 |
| Portabilidade | Binário único para Linux, sem interpretador externo | Princípio de mínimas dependências em `_cegab_rs/ideation.md#alternativas-existentes` | 🟡 |
| Confiabilidade | Zero cargas com falha que alterem o destino | RN-02 | 🟡 |

## 7. Critérios de Aceitação

```gherkin
Cenário: Validar pipeline sem mover dados
  Dado o arquivo examples/pipeline.yaml e o PostgreSQL acessível
  Quando o Engenheiro de Dados executa "etl validate examples/pipeline.yaml"
  Então a saída lista as colunas id, customer_id, total e created_at com seus tipos
  E nenhuma linha da tabela é lida
  E o código de saída é 0

Cenário: Rejeitar configuração inválida
  Dado um arquivo de pipeline com "memory_limit_mb: 0"
  Quando o Engenheiro de Dados executa "etl validate"
  Então a mensagem cita o arquivo, a linha, o campo execution.memory_limit_mb e a faixa de 1 a 65536
  E o código de saída é 2

Cenário: Carga noturna dentro da meta
  Dado a carga de referência e a máquina de 6 GB e 4 vCPUs
  Quando o agendador executa "etl run" com parallelism 4
  Então a carga termina em menos de 4 horas
  E o destino contém os arquivos Parquet e o marcador _SUCCESS
  E o resumo mostra linhas gravadas iguais às linhas nos arquivos

Cenário: Respeitar o limite de memória com escrita lenta
  Dado um limite de memória configurado e um destino mais lento que a origem
  Quando a carga é executada
  Então o pico de memória do pool registrado no log final é menor ou igual ao limite

Cenário: Filtrar e renomear colunas
  Dado uma origem com linhas de amount 50, 150 e nulo
  Quando a pipeline aplica "amount > 100" e "amount as total"
  Então o destino contém só a linha com total 150

Cenário: Falha no meio da carga preserva a carga anterior
  Dado um destino com a carga de ontem e o marcador _SUCCESS
  Quando o disco enche durante a carga de hoje
  Então o código de saída é 1
  E o destino é idêntico ao de ontem
  E a área temporária foi removida

Cenário: Interrupção pelo agendador
  Dado uma carga em andamento
  Quando o processo recebe SIGTERM
  Então o processo termina em menos de 30 segundos com código 143
  E a carga anterior continua no destino

Cenário: Banco de origem indisponível
  Dado o PostgreSQL desligado
  Quando o Engenheiro de Dados executa "etl run"
  Então a mensagem de erro mostra a URL com a senha mascarada
  E o código de saída é 3

Cenário: Variável de ambiente ausente
  Dado um arquivo com "url: ${ORDERS_DB_URL}" e a variável não definida
  Quando o Engenheiro de Dados executa "etl validate"
  Então a mensagem cita ORDERS_DB_URL e source.url
  E nenhuma conexão é tentada

Cenário: Destino relativo ao arquivo de pipeline (RF-04)
  Dado o arquivo /etc/etl/orders.yaml com "path: out/orders"
  Quando o agendador executa "etl run /etc/etl/orders.yaml" a partir do diretório /
  Então os arquivos são gravados em /etc/etl/out/orders

Cenário: Limite de partições simultâneas (RF-06)
  Dado uma origem dividida em 16 partições e "parallelism: 4"
  Quando a carga é executada
  Então em nenhum instante há mais de 4 partições em processamento

Cenário: Bloco de dados maior que o limite de memória (RF-08)
  Dado "memory_limit_mb: 1" e "batch_size" que gera blocos de 4 MB
  Quando a carga é executada
  Então a execução falha de imediato com uma mensagem que cita o tamanho do bloco e o limite
  E sugere reduzir batch_size ou aumentar memory_limit_mb
  E o código de saída é 1

Cenário: Tipos e blocos de escrita no Parquet (RF-11, RF-12)
  Dado uma coluna numeric(12,2), uma coluna timestamptz e "max_row_group_rows: 1000"
  Quando 2500 linhas são gravadas em uma partição
  Então o arquivo tem 3 blocos de escrita
  E a leitura do arquivo devolve decimal(12,2) e timestamp em UTC

Cenário: Origem sem linhas
  Dado uma query que não retorna linhas
  Quando o agendador executa "etl run"
  Então o código de saída é 0
  E o destino contém só o marcador _SUCCESS com rows igual a 0

Cenário: Logs de acompanhamento (RF-19)
  Dado uma carga com 4 partições e intervalo de progresso de 1 segundo
  Quando a carga dura 5 segundos
  Então o log contém 1 registro de início, 4 de fim de partição, 1 de fim de execução e pelo menos 4 de progresso
  E cada registro de progresso mostra linhas, memória usada, limite e pico

Cenário: Saída em JSON para o agendador (RF-21)
  Dado a opção "--log-format json --format json"
  Quando o agendador executa "etl run"
  Então cada linha de stderr é um objeto JSON válido
  E stdout é um único objeto JSON com partitions, rows_read, rows_written, elapsed_secs e peak_memory_bytes

Cenário: Execução simultânea no mesmo destino (RF-22)
  Dado uma carga em andamento sobre out/orders
  Quando uma segunda execução sobre out/orders é iniciada
  Então a segunda execução falha citando o processo que ocupa o destino
  E a primeira execução continua sem interferência

Cenário: Mascarar coluna com dado pessoal (RF-24)
  Dado uma origem com a coluna cpf, o segredo de mascaramento definido e duas linhas com o mesmo cpf
  Quando a carga é executada
  Então nenhum valor original de cpf aparece nos arquivos de destino
  E as duas linhas recebem o mesmo valor mascarado, com 64 caracteres hexadecimais
  E linhas com cpf nulo continuam com cpf nulo

Cenário: Mascaramento obrigatório sem declaração (RF-25)
  Dado uma pipeline que seleciona a coluna email e não declara mascaramento
  Quando a carga é executada
  Então o destino recebe email mascarado

Cenário: Tentativa de excluir coluna obrigatória do mascaramento (RF-25)
  Dado um YAML que tenta retirar telefone da lista de colunas mascaradas
  Quando o Engenheiro de Dados executa "etl validate"
  Então a mensagem informa que cpf, email e telefone são sempre mascaradas
  E o código de saída é 2

Cenário: Segredo de mascaramento ausente (RF-26)
  Dado uma pipeline com a coluna cpf na saída e a variável do segredo não definida
  Quando o Engenheiro de Dados executa "etl validate"
  Então a mensagem cita a variável do segredo
  E nenhuma linha é lida da origem
  E o código de saída é 2

Cenário: Mascaramento de coluna inexistente
  Dado o transform de mascaramento configurado para a coluna inexistente "documento"
  Quando o Engenheiro de Dados executa "etl validate"
  Então a mensagem cita "documento" e as colunas disponíveis
  E o código de saída é 2

Cenário: Aviso de memória acima da máquina-alvo (RF-23)
  Dado "memory_limit_mb: 6000", "parallelism: 4" e blocos de escrita de 64 MB
  Quando o Engenheiro de Dados executa "etl validate"
  Então stderr mostra um aviso com o total estimado de 6256 MB
  E o código de saída continua 0
```

## 8. Prioridade MoSCoW

| Item | MoSCoW | Justificativa |
|------|--------|---------------|
| RF-01 a RF-04 | Must | Sem configuração em YAML não há pipeline declarativa, pedido central da ideação |
| RF-05 a RF-08 | Must | Paralelismo e limite de memória são as duas metas do PRD |
| RF-09, RF-10 | Must | Fazem parte da pipeline de exemplo e do escopo do MVP |
| RF-11 a RF-14 | Must | Destino do MVP; tudo ou nada protege a área de negócio |
| RF-15 a RF-20 | Must | Jornada da persona (validar, agendar, acompanhar) e segurança das credenciais |
| RF-21, RF-22 | Should | Facilitam a integração com o agendador; a carga funciona sem eles |
| RF-23 | Could | Só um aviso; não bloqueia a carga |
| RF-24 a RF-26 | Must | Exigência de LGPD (RN-07); sem eles, colunas pessoais só podem ser removidas |
| RNF de desempenho | Must | É a métrica de sucesso do projeto |

## 9. Esclarecimentos

### Sessão 2026-12-19

- **Q:** Qual é o porte da carga de referência para medir a meta de menos de 4 h?
  **R:** De 100 milhões a 1 bilhão de linhas, ou de 50 a 500 GB (opção b). A tabela exata não foi informada.
- **Q:** Quando uma carga falha perto do fim, o que o MVP deve fazer?
  **R:** Reexecutar a carga inteira no MVP; a retomada a partir das partições concluídas é a primeira evolução depois dele (opção c). Registrado em RN-08.
- **Q:** Os dados extraídos têm exigências de compliance (LGPD)?
  **R:** Sim: algumas colunas precisam ser mascaradas ou removidas (opção b). A remoção já é coberta pelo select (RF-10); o mascaramento entra como RF-24 e RN-07.
- **Q:** O filter deve ser enviado ao `WHERE` da consulta no PostgreSQL (pushdown)?
  **R:** Não no MVP; avaliar depois do primeiro benchmark (opção c).
- **Q:** Os consumidores conferem o `_SUCCESS` antes de ler a pasta de destino?
  **R:** A leitura só acontece em horário comercial, longe do commit noturno; a janela do commit não importa (opção c).
- **Q:** Qual técnica de mascaramento a LGPD exige para as colunas pessoais?
  **R:** Hash irreversível com segredo, HMAC-SHA-256, com o segredo vindo de variável de ambiente; o mesmo valor de origem gera sempre o mesmo valor mascarado (opção a). Registrado em RF-24 e RF-26.
- **Q:** Quais colunas são pessoais e precisam de mascaramento?
  **R:** `cpf`, `email` e `telefone`, além das declaradas no YAML de cada pipeline. Registrado em RN-07 e RF-25.

## 10. Lacunas

Nenhuma dúvida pendente. Lacunas resolvidas na sessão 2026-12-19: porte da carga de referência, retomada após falha, exigência de compliance, técnica de mascaramento e colunas a mascarar. Ver seção 9.

Premissas adotadas, sem bloqueio (🟡; podem ser revistas no plano):

- 🟡 A tabela exata da carga de referência será escolhida no plano, dentro do porte definido em Q1.
- 🟡 O nome da variável de ambiente do segredo de mascaramento é `ETL_MASK_SECRET`, e o segredo tem pelo menos 32 caracteres.
- 🟡 As colunas `cpf`, `email` e `telefone` são reconhecidas pelo nome de saída, sem diferenciar maiúsculas de minúsculas.
- 🟡 O valor de cada coluna é convertido para texto antes do hash; uma coluna mascarada passa a ter tipo texto no destino.
- 🟡 O mascaramento é aplicado depois do último transform declarado, imediatamente antes da escrita, para que nenhum `select` posterior reexponha a coluna.
- 🟡 O mascaramento não tem spec SDD própria em `_cegab_rs/sdd/`; o plano deve incluí-lo, como extensão de `transforms-filter-select` ou em spec nova.
- 🟢 O filtro roda no motor, sem pushdown para o `WHERE` da query, no MVP; reavaliar depois do primeiro benchmark (confirmado em Q4).
- 🟡 Os blocos de escrita do Parquet ficam fora do limite do pool, com teto próprio de 64 MiB por partição ativa (`sdd/pool-memoria.md` OQ-01).
- 🟢 A janela entre apagar a carga anterior e mover a nova no commit é aceitável, porque a leitura só acontece em horário comercial (confirmado em Q5; `sdd/sink-parquet.md` OQ-01).
- 🟡 O agendador é externo (cron ou orquestrador) e só precisa ler o código de saída (`sdd/cli.md` OQ-01).
- 🟡 O gargalo atual está no processamento, não no PostgreSQL; essa premissa deve ser medida antes da otimização (`_cegab_rs/ideation.md#premissas-a-validar`).

## 11. Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-requisitos` | solucao |
| 2026-12-19 | Autovalidação, iteração 2: cenários Gherkin para todos os RFs, siglas expandidas, limite de 3 marcadores de dúvida | solucao |
| 2026-12-19 | `/solucao-clarificar`: 5 respostas integradas; 3 dúvidas resolvidas, 1 nova (técnica de mascaramento); RN-07, RN-08 e RF-24 adicionados | solucao |
| 2026-12-19 | `/solucao-clarificar`, segunda rodada: técnica (HMAC-SHA-256) e colunas definidas; RF-24 detalhado, RF-25 e RF-26 adicionados; zero dúvidas pendentes | solucao |
