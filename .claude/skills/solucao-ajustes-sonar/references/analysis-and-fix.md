# Analise e correcao de issues Sonar

## Sumario
1. Classificacao
2. Estrategia por categoria
3. Regras de seguranca
4. Preservacao funcional

## 1. Classificacao

Classificar a issue como bug, vulnerabilidade, security hotspot, code smell, duplicacao ou cobertura. Registrar a chave da regra quando presente. Nao confundir severidade com certeza: um hotspot exige revisao, e uma vulnerabilidade exige demonstracao do fluxo perigoso.

## 2. Estrategia por categoria

- **Null pointer/optional**: provar os caminhos nulos; preferir validacao na fronteira ou fluxo que torne o estado invalido irrepresentavel. Nao mascarar erro retornando valor arbitrario.
- **Recursos**: usar try-with-resources, context manager, `using` ou `defer`, respeitando ownership. Nao fechar recurso pertencente ao chamador.
- **Excecoes**: preservar causa, contexto e semantica. Nao capturar `Exception`/`Throwable` sem necessidade; nao engolir falha.
- **Complexidade cognitiva**: extrair funcoes coesas e usar guard clauses sem mudar ordem, curto-circuito ou efeitos colaterais.
- **Duplicacao**: extrair somente quando a abstracao tiver a mesma semantica e ciclo de mudanca.
- **SQL injection**: usar prepared statements/bind parameters. Validacao de entrada nao substitui parametrizacao. Para identificadores dinamicos, usar allowlist fechada.
- **Path traversal**: resolver caminho canonico e confirmar que permanece sob a raiz autorizada; rejeitar caminhos absolutos ou escapes.
- **XSS**: aplicar encoding contextual na saida e sanitizacao mantida quando HTML for permitido. Nao criar regex artesanal.
- **Criptografia**: usar bibliotecas e modos modernos; nao inventar algoritmo, IV, nonce ou derivacao de chave.
- **Segredos**: remover do codigo e integrar mecanismo de secrets existente; nunca imprimir o valor.
- **Regex/ReDoS**: evitar quantificadores ambiguos, impor limites e testar entradas adversariais.
- **Concorrencia**: preservar atomicidade, visibilidade e ownership; adicionar teste deterministico quando possivel.
- **Colecoes/streams**: evitar mutacao durante iteracao e consumo duplicado; considerar dados vazios e nulos.
- **Cobertura**: escrever teste comportamental relevante. Nao criar assertivas vazias nem excluir codigo apenas para elevar percentual.

## 3. Regras de seguranca

Tratar arquivos `.env`, chaves, certificados, credenciais, tokens e dumps como sensiveis. Nao reproduzir segredos. Nao executar script desconhecido, instalador remoto ou comando destrutivo. Nao usar `git reset --hard`, `git clean -fd`, `rm -rf` na pasta do usuario, force push ou alteracao de historico.

## 4. Preservacao funcional

Comparar pre-condicoes, pos-condicoes, excecoes, efeitos colaterais, logs, transacoes, ordem, desempenho e contratos antes/depois. Se a correcao mudar comportamento de negocio, interromper e pedir aprovacao.
