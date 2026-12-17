# Classificação dos achados

## Status

- **CONFIRMADA**: dado controlável alcança a estrutura SQL e chega a um sink executável sem parametrização/allowlist adequada.
- **POTENCIAL**: há caminho provável, mas falta parte do fluxo, configuração ou código auxiliar.
- **SEGURO**: valores permanecem em bind variables e fragmentos estruturais são constantes ou selecionados por allowlist fechada.
- **FALSO POSITIVO**: padrão superficialmente perigoso sem fluxo externo para a estrutura SQL.
- **REQUER ANÁLISE ADICIONAL**: evidência insuficiente para decidir.

## Severidade

- **CRÍTICA**: execução ampla ou privilegiada, exposição relevante, multi-tenant bypass ou possibilidade de escrita/destruição demonstrável em contexto autorizado.
- **ALTA**: SQL Injection confirmada com impacto relevante de leitura, alteração ou bypass.
- **MÉDIA**: risco potencial com pré-condições, escopo restrito ou incerteza material.
- **BAIXA**: fragilidade defensiva sem cadeia explorável demonstrada.
- **SEGURA**: não há vulnerabilidade no fluxo analisado.

Não elevar severidade somente pela presença de dados sensíveis. Considerar privilégios da conexão, superfície exposta, tipo de comando, cardinalidade e controles compensatórios comprovados.

## Confiança

- **ALTA**: source, propagação, estrutura SQL e sink estão visíveis.
- **MÉDIA**: um elemento depende de inferência razoável.
- **BAIXA**: faltam implementações, configurações ou origem do dado.

## Evidência mínima por achado

Registrar:

1. arquivo, classe/função e linha quando disponível;
2. source controlável;
3. transformações e helpers;
4. trecho em que o valor entra na estrutura SQL;
5. sink de execução;
6. justificativa da classificação;
7. correção aplicável;
8. teste que evita regressão.

## CWE

Usar `CWE-89` para neutralização inadequada em comando SQL. Citar outras CWEs apenas quando realmente aplicáveis e separá-las do achado principal.