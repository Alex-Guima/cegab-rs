---
name: solucao-criar-mcp-incremental-quarkus
description: Adiciona, de forma incremental e uma funcionalidade por vez, novas Tools MCP e Resources REST de diagnóstico a um servidor MCP Java Quarkus existente, em geral criado pela skill solucao-criar-mcp-quarkus, sem recriar o scaffold. Pergunta primeiro o diretório do plano e inspeciona o projeto, as convenções, as classes compartilhadas e o estado Git antes de qualquer alteração. Coleta o domínio, a documentação, o Swagger/OpenAPI, a DDL e as operações desejadas, e exige confirmação de cada tool e de qualquer operação de escrita, implementando apenas leitura por padrão. Implementa somente o escopo confirmado, com rastreabilidade a specs, Swagger e DDL e com alterações mínimas em arquivos compartilhados. Preserva tools, endpoints, configurações OIDC/APIM, coleções Postman e o README existentes. Cria testes com cobertura de linhas e branches nas classes novas, atualizando Postman e README. Deve ser utilizada quando o usuário solicitar a inclusão de uma nova tool ou funcionalidade em um servidor MCP Quarkus existente.
argument-hint: 'Descreva a nova funcionalidade MCP e informe a documentação de referência'
user-invocable: true
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  team: newproject
  role: arquitetura
---

# Implementação incremental de funcionalidades MCP em Quarkus

Adiciona uma funcionalidade por vez a um servidor MCP Quarkus já existente, tipicamente criado pela skill `solucao-criar-mcp-quarkus`. O foco é preservar o comportamento e os arquivos já existentes: **não recriar o projeto, não executar scripts de scaffold e não substituir arquivos inteiros para incluir uma funcionalidade**.

## Princípios de segurança contra regressões

1. Inspecione o estado atual do repositório, os padrões locais e os arquivos que serão afetados antes de editar.
2. Restrinja as alterações ao escopo solicitado e confirmado. Não faça refatorações gerais, atualizações de dependências, mudanças de configuração OIDC/APIM nem alterações em funcionalidades não relacionadas.
3. Antes de editar, identifique os arquivos existentes e registre o estado Git/diff, quando disponível. Nunca descarte alterações locais do usuário nem sobrescreva arquivos preexistentes.
4. Adicione novas classes e testes em vez de modificar classes existentes, sempre que isso atender ao requisito. Se uma alteração compartilhada for inevitável (por exemplo, extensão de `UtilTools`, `application.properties`, Postman ou README), faça a menor mudança compatível e preserve todas as entradas existentes.
5. Não remova nem renomeie tools, endpoints, parâmetros, variáveis, coleções, testes ou documentação existentes sem autorização explícita.
6. Não execute `clean` nem recompile/package enquanto uma instância do `quarkus-run.jar` do mesmo projeto puder estar usando arquivos de `target`. Verifique o processo e peça/efetue parada segura conforme os scripts documentados pelo próprio projeto.
7. Se não for possível provar a compatibilidade ou se a documentação conflitar, pare apenas a parte afetada, apresente a lacuna e não invente contrato ou regra.

## Quando utilizar

Use esta skill quando o usuário solicitar adicionar uma nova tool MCP, novo domínio de consulta, endpoint REST de diagnóstico para uma tool, ou outra funcionalidade MCP em um projeto Quarkus já criado. Não use para criar um novo servidor do zero; para isso use `solucao-criar-mcp-quarkus`.

## 1. Registro da execução

Antes de iniciar a análise da funcionalidade, pergunte em qual diretório completo o usuário quer manter o plano desta execução. Use a pergunta literal: **"Em qual diretório completo você quer que eu crie e mantenha o plano desta execução incremental?"** Não derive o local do workspace nem reutilize automaticamente um diretório existente sem confirmação explícita.

Após a resposta:

- Use o diretório informado; crie-o se não existir, sem alterar arquivos que já estejam nele.
- Crie um arquivo por execução com nome `AAAA-MM-DD-HHmm-solucao-criar-mcp-incremental-quarkus.md`; se já existir, acrescente um sufixo numérico livre.
- Atualize o plano durante o trabalho, não somente ao final. Registre a solicitação, perguntas e respostas, decisões, arquivos inspecionados/criados/alterados, comandos e resultados, erros/correções, testes/cobertura, build e pendências.
- Registre cada mensagem do usuário integralmente e um resumo fiel das respostas do agente, em ordem cronológica, sem omitir requisitos ou decisões. Não registre segredos, tokens, API keys, senhas, dados pessoais sensíveis; substitua-os por `[REDACTED]`.
- A execução só está concluída quando o plano foi atualizado e o resumo final informa o caminho completo desse arquivo.

Modelo mínimo:

```markdown
# Plano - solucao-criar-mcp-incremental-quarkus - <AAAA-MM-DD HH:mm>

Diretório escolhido pelo usuário: <caminho>

## Solicitação original
## Escopo e critérios de aceite
## Histórico da conversa
## Perguntas e respostas
## Arquivos inspecionados
## Passo a passo e decisões
## Validações e resultados
## Arquivos criados/alterados
## Pendências
## Resultado final
```

## 2. Reconhecimento do projeto existente

Antes de pedir detalhes já presentes no pedido ou de alterar qualquer arquivo:

1. Confirme que o diretório aberto é o projeto alvo e que ele contém uma aplicação existente. Não presuma que a estrutura é igual ao template da skill de scaffold.
2. Inspecione `pom.xml`, `README.md`, `src/main/resources/application.properties`, fontes e testes relevantes, coleções `postman/`, e a configuração de JaCoCo. Identifique `groupId`, `artifactId`, Java/Quarkus/MCP versions, pacote-base, extensões, estilo de injeção, convenções de nomes, testes e layout real.
3. Leia as classes compartilhadas que a nova funcionalidade poderá usar, especialmente `UtilTools`, classes de configuração, exemplos de Tools/Resources já implementados e seus testes. Descubra quais helpers e comportamentos já existem antes de propor novos.
4. Verifique `git status --short`/diff, quando o repositório Git estiver disponível, para distinguir alterações do usuário. Não reverta nem reformate alterações preexistentes.
5. Se o projeto não for um servidor MCP Quarkus, ou não for possível identificar estrutura e convenções com segurança, interrompa e explique o impedimento em vez de aplicar o scaffold.

## 3. Coleta obrigatória de requisitos e insumos

Pergunte somente o que ainda não foi informado, em mensagens claras. Antes da implementação, obtenha:

1. **Domínio/funcionalidade** e resultado esperado da nova tool.
2. **Caminho absoluto** para a documentação de referência (pasta ou arquivos com specs/regras/payloads). Não procure nem presuma sua localização. Validar que o caminho existe e ler os documentos pertinentes.
3. **Caminho absoluto do Swagger/OpenAPI** (`.json`, `.yaml`, `.yml`) que define o contrato da API externa. Pergunte sempre. Se não existir, o usuário pode responder que não possui; só derive um contrato se outros documentos sustentarem cada campo e operação, apresente o resumo e aguarde confirmação explícita antes de implementar.
4. **Caminho absoluto da DDL**, perguntar sempre. A resposta pode ser que não existe/não se aplica; nesse caso registrar que tipos, tamanhos, nulabilidade, chaves e domínios não foram conferidos contra DDL.
5. Quais operações e filtros devem virar tools, incluindo confirmação explícita para qualquer operação mutável (`POST`, `PUT`, `PATCH`, `DELETE`). Por padrão, implementar apenas leitura.

Se paths forem relativos/incompletos, peça novamente os absolutos. Se os arquivos não existirem ou houver conflito de contrato, pergunte e não implemente as partes ambíguas.

### Fonte de verdade e limites de inferência

- Swagger/OpenAPI define path publicado, método, parâmetros, obrigatoriedade, tipos e schema de resposta.
- Specs definem objetivo, nomes/descrições, perguntas exemplo e regras de negócio.
- DDL define estrutura e limites do dado.
- A documentação fornecida é a única fonte de contrato. Nunca copie endpoints, nomes, regras ou textos de exemplos de outros domínios/projetos. Exemplos existentes servem apenas para entender o padrão local.
- Leia todos os arquivos relevantes das pastas informadas e liste-os no plano.
- Se Swagger estiver ausente, crie/alterar `docs/swagger/openapi.yaml` somente a partir de evidência documental suficiente. Mostre ao usuário paths, métodos, parâmetros e schemas derivados e espere confirmação. Não invente status HTTP, resposta, campo ou prefixo APIM.
- Em divergências entre Swagger, specs e DDL, solicite decisão do usuário e registre-a.
- Para cada tool proposta, apresente nome, descrição, endpoint completo da API externa (incluindo prefixo APIM), argumentos e natureza de leitura/mutação; solicite confirmação antes de escrever código.
- `url.apim`, OIDC, chaves e demais configurações existentes devem ser preservadas. Nunca gravar URL de ambiente ou credenciais no código. Nunca solicitar, registrar ou incluir tokens, API keys ou segredos reais em arquivos, logs, Postman ou plano.

## 4. Plano de alteração mínimo

Antes de editar, escreva no plano uma lista curta de arquivos novos e existentes que provavelmente serão afetados, explicando a necessidade. Aplique o menor conjunto de mudanças:

- Adicione uma classe `tools` por domínio/tag coerente, com uma tool por combinação de operação/filtros confirmada.
- Adicione um `resource` REST de diagnóstico por domínio, delegando à tool; preserve o padrão e autenticação OIDC existentes.
- Adicione testes unitários para todas as classes novas e altere testes existentes somente se uma API compartilhada mudar.
- Adicione uma coleção Postman por Resource novo ou mescle no formato já adotado, sem substituir itens/coleções preexistentes.
- Atualize somente a seção `Tools MCP disponíveis` do README existente, preservando o restante.
- Alterações em `UtilTools`, `Constantes`, `application.properties` ou `pom.xml` precisam ser justificadas pelo requisito e cobertas por testes; não adicionar helpers duplicados.

Antes de aplicar qualquer mudança compartilhada que possa afetar tools existentes, compare a assinatura/semântica atual e explique no plano como a compatibilidade será mantida. Se a alteração não for necessária, não a faça.

## 5. Implementação de Tools e Resources

Siga primeiro as convenções verificadas no próprio projeto. Para a forma MCP de referência, consulte `../solucao-criar-mcp-quarkus/references/guia-geracao-funcionalidades.md`, especialmente as seções de tools, Resources, testes e Postman; adapte o padrão às versões e classes realmente presentes. A referência não autoriza copiar funcionalidades nem atualizar o projeto ao template.

### Tools

- Use `@ApplicationScoped`, `@Tool` e `@ToolArg` disponíveis na versão instalada; mantenha nomes kebab-case e descrições fundamentadas nas specs.
- `readOnlyHint = true` e `destructiveHint = false` para consultas. Para mutações, implementar somente após pedido explícito e confirmação, com hints coerentes e validações apropriadas.
- Use endpoint/prefixo exatamente conforme OpenAPI confirmado. Use os helpers atuais (`executarTool`, `adicionarObrigatorio`, normalizadores, encoding, ocultação de parâmetros sensíveis etc.) se cobrirem o caso; não crie comportamento paralelo nem quebre assinaturas existentes.
- Valide argumentos obrigatórios, formatos e limites com base no contrato/DDL. Parâmetros opcionais ausentes ou vazios devem respeitar o contrato.
- Nunca logue tokens, API keys ou dados pessoais completos. Não introduza valores secretos nem URLs fixas.

### Resources REST de diagnóstico

- Exponha um endpoint por tool, seguindo rotas, anotações e estilo de injeção já existentes. Cada método deve delegar à tool sem duplicar regras de negócio.
- Use os nomes de query/path params definidos no contrato confirmado e mantenha as regras OIDC globais do projeto.

### Compatibilidade

- Não alterar contratos de tools já existentes, nomes publicados, parâmetros, defaults ou comportamento de helpers compartilhados, salvo solicitação explícita.
- Evitar colisões de nomes de classe, `@Tool.name`, rotas REST, tags e nomes de coleção; procurar usos e classes semelhantes antes de criar.
- Não adicionar dependência Maven se a versão existente já oferece a funcionalidade necessária. Alterações em dependências/configuração requerem justificativa e validação explícita.

## 6. Testes e artefatos

Crie testes para as classes novas usando as bibliotecas e técnicas que o projeto já utiliza. Para Tools, quando compatível com a arquitetura existente, use um `HttpServer` local efêmero para verificar método, path, query, headers relevantes, resposta, e falhas. Não use `@QuarkusTest` se os testes existentes não inicializam Quarkus e OIDC. Para Resources, use stub/fake da Tool para verificar status, payload e argumentos delegados.

Cubra pelo menos:

- sucesso de cada tool;
- parâmetro obrigatório inválido/ausente e regras específicas de formato;
- valores opcionais ausentes, vazios e válidos;
- paginação/defaults somente quando previstos no contrato;
- resposta HTTP não 2xx, resposta vazia ou erro de transporte tratados pelo código;
- status e repasse correto no Resource;
- comportamento relevante de mascaramento de dados sensíveis.

Busque 100% de linhas e branches nas classes novas, sem alterar a cobertura dos componentes existentes. Se 100% não for possível por limitação técnica, documente as linhas/branches e justificativa; não reduza a configuração global nem exclua código para mascarar cobertura.

Postman:

- Confira se já há padrão de coleção para domínio semelhante.
- Crie coleção para o novo Resource ou mescle no local definido pelo projeto, preservando todos os itens existentes.
- Use `{{baseUrl}}` e placeholders seguros (`{{token}}` vazio se bearer auth for o padrão); nunca tokens reais.
- Inclua somente exemplos de parâmetros/payload sustentados pela documentação.

README:

- Atualize somente a tabela/seção de tools disponíveis, sem substituir o arquivo inteiro.
- Registre nome, descrição, endpoint APIM e rota REST com base nos contratos confirmados.

## 7. Validação incremental obrigatória

Execute em etapas, usando os comandos e scripts existentes do projeto:

1. Rode primeiro os testes focados nas classes novas e dependências compartilhadas afetadas.
2. Rode a suíte completa (`mvnw.cmd test` no Windows ou o comando de wrapper equivalente no ambiente) e confira o resultado real do Surefire/JaCoCo. Não declare sucesso com base apenas em logs parciais.
3. Faça build/package se for necessário para verificar compilação e empacotamento; antes de `clean`, confirme que não há instância `quarkus-run.jar` bloqueando `target`. Prefira não limpar se não for necessário.
4. Revise `git diff` para confirmar que não houve mudanças fora do escopo e que arquivos preexistentes mantiveram conteúdo. Valide o JSON da coleção Postman.
5. Reinicie e faça smoke test apenas se ambiente e scripts locais estiverem disponíveis, sem sobrescrever configuração nem expor segredos. Verifique primeiro o endpoint de health já documentado no projeto; valide o endpoint novo com autenticação/configuração autorizada. Não interprete `401` como defeito quando a rota exige OIDC e não há token de teste.
6. Se uma validação falhar por causa de ambiente externo (OIDC, APIM, DB, certificado ou credencial), diferencie claramente falha ambiental de falha de código e não altere configurações de segurança para contornar.
7. Se algo quebrar, corrija somente causa relacionada à alteração e repita as validações pertinentes. Não faça mudanças especulativas para tornar verde uma suíte preexistente com falhas não relacionadas.

## 8. Checklist de conclusão

- [ ] Projeto existente reconhecido; nenhum scaffold recriado.
- [ ] Estado/diff anterior considerado; nenhum trabalho do usuário descartado.
- [ ] Contratos, regras e nomes rastreáveis às fontes confirmadas.
- [ ] Alterações limitadas à funcionalidade incremental; compartilhados alterados minimamente.
- [ ] Tools mutáveis implementadas somente com confirmação explícita.
- [ ] Testes focados e suíte completa executados; cobertura das novas classes verificada.
- [ ] Postman preservado/atualizado e README atualizado sem perda de conteúdo.
- [ ] Diff revisto e regressões/limitações reportadas com transparência.
- [ ] Plano de execução atualizado, sem segredos.

## Resultado esperado

A nova funcionalidade MCP estará integrada ao servidor existente, será rastreável a contratos e regras confirmados, terá testes e documentação correspondentes, e não exigirá refazer o scaffold nem alterar comportamentos alheios ao escopo. O resumo final deve listar arquivos criados/alterados, testes/build/cobertura, limitações e o caminho completo do plano.
