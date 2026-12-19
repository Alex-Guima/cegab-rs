# Personas e Jornadas

> Selo 🟡 PLANEJADO em todos os itens.

## Persona 1: Engenheiro de Dados
- **Perfil:** 🟡 Engenheiro de dados que define pipelines em YAML e as executa via CLI.
- **Contexto:** 🟡 Chega de manhã e encontra a carga noturna de tabelas grandes ainda rodando, ou interrompida por estouro de memória; hoje uma carga chega a 42 horas.
- **Nível técnico:** 🟡 Avançado, em SQL e Python (incluindo scripts com pandas).
- **Dor principal:** 🟡 Os ETLs atuais, em scripts Python com pandas, carregam tudo em memória: são lentos e estouram a memória nas cargas noturnas de tabelas grandes.
- **Objetivo final:** 🟡 Entregar dados atualizados para a área de negócio com mais agilidade, sem levar dias para isso.

### Jornada principal
1. 🟡 Escrever o YAML da pipeline (origem PostgreSQL, transformações filter/select, destino Parquet)
2. 🟡 Validar a pipeline com `etl validate` antes de agendar
3. 🟡 Configurar o limite de memória do pool e o paralelismo das partições
4. 🟡 Agendar a carga noturna com `etl run`
5. 🟡 Acompanhar a execução pelo progresso e pelo consumo de memória
6. 🟡 Encontrar a carga concluída antes do expediente
7. 🟡 Disponibilizar os dados atualizados para a área de negócio

---
Gerado por solucao-pesquisador em 2026-12-19T15:27:30-03:00
Fonte: ideation.md, entrevista com o usuário
