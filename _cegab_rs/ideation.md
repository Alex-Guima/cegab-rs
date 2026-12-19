# Ideation, Motor ETL (cegab-rs)

> Selo 🟡 PLANEJADO em todos os itens, sujeito a validação.

## Brief original
Evoluir o Motor ETL em Rust sobre Apache Arrow

## Problema
🟡 Engenheiros de dados sofrem com ETLs lentos que consomem muita memória. A dor aparece nas **cargas noturnas de tabelas grandes**: os jobs estouram a memória e demoram demais, chegando a **42 horas** de execução.

🟡 Há também a necessidade de **especificar a pipeline em arquivos YAML**, em vez de codificá-la.

## Valor entregue
🟡 O engenheiro de dados passa a executar pipelines que **não estouram a memória** e que são **mais rápidas**.

## Alternativas existentes
🟡 **Scripts Python com pandas** (solução atual): carregam todo o conjunto de dados em memória, o que causa o estouro e a lentidão nas tabelas grandes.

🟡 **Outras engines e ferramentas, descartadas por princípio:** o objetivo do projeto é executar pipelines **sem depender de muitas coisas externas**. O README do repositório registra que o motor usa execução própria, sem DataFusion nem Polars.

## Público-alvo (bruto)
🟡 Engenheiro de dados que define pipelines em YAML e as executa via CLI.

## Métricas de sucesso
🟡 **Tempo da carga noturna:** reduzir de 42 h para **menos de 4 h** (unidade: horas de execução fim a fim; alvo: < 4 h; prazo: 3 meses).

🟡 **Memória:** o consumo **nunca passa do limite configurado no pool de memória** (unidade: bytes em uso frente ao limite do pool; alvo: 0 ultrapassagens).

🟡 Volume de referência da carga (linhas e GB): [INDEFINIDO, validar com usuário]

## Premissas a validar
🟡 1. **O gargalo está no processamento, não no PostgreSQL.** Se a lentidão estiver no banco de origem (I/O, locks, plano de consulta) ou na rede, um motor de processamento mais rápido não leva a carga a menos de 4 h.

🟡 Outras premissas críticas: [INDEFINIDO, validar com usuário]

## Notas
🟡 **Ponto de partida, segundo o README do repositório:** a fonte PostgreSQL já funciona (schema derivado da consulta, partições por faixa de chave, cursor no servidor, batches Arrow). O runtime, o pool de memória, os transforms filter/select, o sink Parquet e a configuração YAML com CLI existem só como assinaturas (`todo!()`).

🟡 **Direção registrada no README:** processamento em batch primeiro, streaming (Kafka) depois; batches Arrow `RecordBatch`; partições em paralelo; pool de memória limitando os bytes em trânsito, para que sinks lentos freiem fontes rápidas (backpressure).

🟡 A meta de memória ("nunca passar do limite do pool") depende de o pool ser respeitado em todo o caminho de dados, da fonte ao sink.

🟡 A meta de tempo (42 h para menos de 4 h) exige um ganho acima de 10 vezes e deve ser medida sobre uma carga de referência ainda não definida.

---
Gerado por solucao-idealizador em 2026-12-19T15:25:50-03:00
Fonte: newproject-brief.md, entrevista com o usuário; contexto técnico do README.md do repositório
