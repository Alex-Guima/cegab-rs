# Modelo obrigatório de relatório

## 1. Resumo executivo

Informar:
- escopo efetivamente analisado;
- linguagens, frameworks e bancos identificados;
- quantidade de ocorrências confirmadas, potenciais, seguras, falsos positivos e pendentes;
- maior severidade;
- limitações materiais da análise.

Não apresentar contagem exata quando o escopo fornecido estiver incompleto.

## 2. Matriz de resultados

| ID | Local | Source | Sink | Status | Severidade | Confiança | CWE |
|---|---|---|---|---|---|---|---|

## 3. Análise detalhada

Para cada ocorrência:

### [ID] [título objetivo]

- **Local:** arquivo, símbolo e linha se disponível
- **Status:**
- **Severidade:**
- **Confiança:**
- **CWE:**
- **Source:**
- **Sink:**

**Fluxo do dado**

`source -> transformação -> construção SQL -> sink`

**Evidência**

Incluir somente o menor trecho necessário.

**Justificativa**

Explicar por que o dado altera ou não altera a estrutura SQL.

**Correção recomendada**

Fornecer código compatível com a stack e preservar a semântica original.

**Teste de regressão**

Descrever ou implementar o teste aplicável.

## 4. Falsos positivos e fluxos seguros

Explicar trechos suspeitos que são seguros, como concatenação exclusiva de constantes e bind variables corretas.

## 5. Pendências

Listar arquivos, helpers, procedures, configurações ou consumidores necessários para concluir itens de baixa confiança.

## 6. Plano de correção

Ordenar por:
1. vulnerabilidades confirmadas expostas;
2. fluxos de escrita ou privilégio elevado;
3. riscos potenciais que exigem abertura de dependências;
4. hardening e prevenção de regressão.

## 7. Checklist final

- [ ] Entradas externas não entram na estrutura SQL
- [ ] Valores usam bind variables
- [ ] Listas `IN` são parametrizadas
- [ ] `LIKE` mantém o valor parametrizado
- [ ] Identificadores e ordenação usam allowlist fechada
- [ ] SQL nativo/raw foi revisado
- [ ] Procedures com SQL dinâmico foram revisadas
- [ ] Helpers de montagem SQL foram revisados
- [ ] Testes de regressão foram definidos
- [ ] Limitações e pendências foram declaradas