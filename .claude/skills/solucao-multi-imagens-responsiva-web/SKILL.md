---
name: solucao-multi-imagens-responsiva-web
description: Converte uma sequência de imagens ou capturas de tela de interface (PNG, JPG, JPEG ou WEBP), na ordem do fluxo de navegação, em um protótipo web navegável, responsivo e editável, entregue em ZIP com uma página HTML por tela, CSS e JavaScript compartilhados, assets, README e RISK-REVIEW.md. Por padrão, não usa frameworks nem dependências externas. Antes de gerar, pergunta a quantidade de imagens, o caminho de cada uma e o diretório de destino. Identifica o objeto que aciona cada transição (botão, link, aba, menu ou card), confirma os casos ambíguos e apresenta o mapa de navegação para aprovação. Implementa apenas os componentes visíveis nas imagens, sem backend, e valida links, acessibilidade e assets na pasta e no ZIP. Deve ser utilizada para gerar protótipos navegáveis a partir de duas ou mais imagens que representem um fluxo; para uma única tela, deve-se usar solucao-imagem-responsiva-web.
argument-hint: 'Quantidade de imagens, caminho completo de cada uma na ordem da navegação, objeto que abre a próxima tela e diretório de destino do ZIP (ex.: 2 imagens; /Users/<usuario>/telas/login.png, /Users/<usuario>/telas/painel.png; botão "Entrar"; /Users/<usuario>/entregas)'
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  role: arquitetura
  team: web
---

# Multi-Imagens to Responsiva Web ZIP

## Objetivo

Receber uma sequência de imagens de referência, na ordem da navegação, e entregar um projeto web executável e editável em ZIP. Cada imagem vira uma página HTML (ou um estado de tela, quando confirmado pelo usuário), ligada à seguinte pelo objeto de interface que a aciona. O projeto usa HTML5 semântico, CSS responsivo compartilhado, JavaScript local, assets tratados, validação automatizada e revisão dos arquivos com maior risco de erro.

## Entrada

- Quantidade de imagens a converter.
- Path completo de cada imagem (PNG, JPG, JPEG ou WEBP), na sequência da navegação.
- Objeto de cada tela que abre a próxima (botão, link, aba, item de menu, card etc.).
- Path completo do diretório onde o ZIP final deve ser salvo.
- Opcionalmente: tecnologia, resolução, comportamento ou nível de fidelidade desejado.

Se a tecnologia não for informada, usar HTML5, CSS3 e JavaScript sem frameworks e sem dependências externas.

## Coleta obrigatória antes da conversão

Não criar arquivos antes de concluir as etapas A a D. A inspeção das imagens nessa fase limita-se à etapa C (identificar objetos clicáveis candidatos); a análise visual completa para conversão só começa após a confirmação da etapa D. Usar a ferramenta de perguntas interativas disponível no ambiente (por exemplo, `vscode_askQuestions`) para abrir as caixas de entrada; se ela não existir, fazer as mesmas perguntas em texto e aguardar a resposta.

### A. Quantidade de imagens

1. Perguntar: "Quantas imagens devem ser convertidas em HTML?"
2. Aceitar somente número inteiro maior ou igual a 1. Se a resposta for inválida, explicar o motivo e perguntar novamente.
3. Se o usuário já tiver informado a quantidade e todos os caminhos na mensagem inicial, apenas confirmar a ordem recebida e seguir para a etapa C.

### B. Caminho de cada imagem, na sequência da navegação

1. Com a quantidade `N` definida, abrir `N` caixas de entrada de texto livre, uma por imagem, na mesma rodada de perguntas:
   - cabeçalho: `Imagem 1 de N`, `Imagem 2 de N`, ..., `Imagem N de N`;
   - pergunta da primeira: "Informe o caminho completo da imagem 1 (tela inicial da navegação).";
   - pergunta das demais: "Informe o caminho completo da imagem i (tela aberta a partir da imagem i-1).".
2. Na mesma rodada, incluir uma caixa para o diretório de destino do ZIP, se ele ainda não tiver sido informado.
3. Se a ferramenta limitar a quantidade de perguntas por chamada, abrir as caixas em lotes consecutivos, preservando a numeração e a ordem.
4. A ordem das caixas define a sequência da navegação: imagem 1 → imagem 2 → ... → imagem N.
5. Validar cada caminho: arquivo existente, legível e com formato suportado. Validar também que o diretório de destino pode ser criado ou gravado.
6. Se algum caminho falhar, informar qual imagem falhou e o motivo, e reabrir somente as caixas inválidas. Não escolher arquivo ou diretório substituto por conta própria.
7. Se o mesmo arquivo aparecer em mais de uma posição, perguntar se a repetição é intencional (por exemplo, retorno a uma tela anterior).

### C. Objeto que abre a próxima imagem

Para cada transição `imagem i → imagem i+1`:

1. Inspecionar a imagem `i` e listar os objetos clicáveis candidatos (botões, links, abas, itens de menu, cards, ícones).
2. Considerar o objeto identificado sem dúvida somente quando houver um único candidato cujo texto visível é igual ao título ou ao rótulo principal da imagem `i+1` (comparação sem diferença de maiúsculas e acentos).
3. Em caso de dúvida, perguntar: "Qual objeto da imagem i deve abrir a imagem i+1?". Oferecer os candidatos encontrados como opções, marcar o mais provável como recomendado e permitir resposta livre. Se nenhum candidato for encontrado na imagem `i`, fazer a mesma pergunta diretamente, sem listar opções, e permitir resposta livre.
4. Agrupar na mesma rodada todas as transições com dúvida, uma pergunta por transição.
5. Perguntar também, quando não for evidente:
   - se a imagem `i+1` é uma página nova ou um estado da mesma página (modal, aba, pop-up, painel expandido);
   - se a tela `i+1` deve oferecer retorno à tela `i` e por qual objeto.
6. Não inventar gatilhos de navegação. Se o usuário informar um objeto que não existe na imagem, apontar a divergência e perguntar novamente.

### D. Confirmar o mapa de navegação

Registrar e apresentar ao usuário, de forma breve, o mapa de navegação antes de gerar arquivos:

| Ordem | Imagem | Arquivo gerado | Objeto que abre a próxima | Tipo |
|---|---|---|---|---|
| 1 | `<caminho>` | `index.html` | botão "Solicitar" | página |
| 2 | `<caminho>` | `tela-02-<nome>.html` | — | página |

O mesmo mapa deve constar no README do projeto.

## Estrutura padrão

```text
projeto/
├── index.html                 # imagem 1
├── tela-02-<nome>.html        # imagem 2
├── tela-NN-<nome>.html        # imagem N
├── README.md
├── RISK-REVIEW.md
└── assets/
    ├── css/styles.css         # compartilhado
    ├── js/app.js              # compartilhado
    └── imagens/
```

- A imagem 1 sempre gera `index.html`.
- As demais geram `tela-NN-<nome>.html`, com `NN` de dois dígitos na ordem da navegação e `<nome>` descritivo em minúsculas.
- Telas confirmadas como estado da mesma página (modal, aba, pop-up) não geram arquivo próprio; são implementadas no HTML da tela de origem.

## Fluxo obrigatório

### 1. Inspecionar as imagens

Para cada imagem, na ordem da navegação:

1. Usar o path informado na etapa B.
2. Registrar dimensões e formato.
3. Examinar cabeçalho, navegação, banner, textos, formulários, cards, tabelas, gráficos, acordeões, rodapé, cores, tipografia, bordas, sombras e espaçamentos.
4. Identificar elementos comuns entre as telas (cabeçalho, rodapé, menus, tokens visuais) para reaproveitá-los de forma consistente.
5. Identificar comportamentos prováveis e estados responsivos.
6. Não inventar integrações reais nem dados sensíveis.

### 2. Planejar

Definir:

- HTML semântico de cada página;
- mapa de navegação confirmado na etapa D;
- tokens CSS compartilhados;
- breakpoints para desktop, tablet e celular;
- componentes interativos;
- assets que podem ser recortados;
- requisitos de acessibilidade;
- estratégia de validação e revisão de risco.

### 3. Preparar o projeto

- Trabalhar em diretório temporário.
- Manter somente o ZIP final no diretório de entrega.
- Usar nomes de arquivos descritivos, minúsculos e caminhos relativos.

### 4. Gerar assets

- Recortar somente fotografias, banners, logotipos ou elementos reutilizáveis.
- Não usar a captura completa como página de fundo.
- Recriar controles e layout com HTML/CSS.
- Preservar proporção e evitar redimensionamento destrutivo.
- Preferir PNG para conteúdo gráfico/textual e JPEG/WebP para fotografias quando apropriado.
- Se um recorte tiver largura ou altura menor que 64 px, ou estiver visivelmente pixelizado quando exibido em 2x, registrar a limitação no README.

### 5. Criar HTML

Criar um arquivo HTML por página do mapa de navegação. Cada página deve:

- ligar o objeto confirmado na etapa C à próxima tela: `<a href="tela-NN-<nome>.html">` para navegação entre páginas, ou botão com `aria-controls`/`aria-expanded` para estados na mesma página;
- manter o texto visível do objeto igual ao da imagem;
- incluir o retorno à tela anterior somente quando confirmado ou visível na imagem;
- usar um `<title>` próprio e coerente com a tela;
- carregar o mesmo `assets/css/styles.css` e `assets/js/app.js`.

Além disso, cada página deve:

- usar `lang="pt-BR"`, salvo pedido diferente;
- conter `meta charset` e `meta viewport`;
- usar `header`, `nav`, `main`, `section`, `form`, `table` e `footer` quando aplicável;
- associar `label` a campos;
- usar textos legíveis da referência;
- usar IDs únicos;
- possuir âncoras com destinos existentes;
- referenciar CSS, JS e imagens por caminhos relativos;
- funcionar localmente.

### 6. Criar CSS

O CSS deve:

- usar variáveis em `:root`;
- reproduzir proporções, cores e hierarquia visual;
- usar Grid e Flexbox;
- incluir breakpoints para tablet e celular;
- tratar overflow de tabelas e conteúdos largos;
- manter foco visível;
- respeitar `prefers-reduced-motion`;
- evitar dependências de CDN;
- evitar dimensões rígidas que quebrem o layout.

### 7. Criar JavaScript funcional

Implementar cada item abaixo que tenha elemento correspondente visível em pelo menos uma das imagens; para os demais, não criar o recurso. Listar no README quais foram implementados.

- menu móvel;
- máscara e validação de formulário;
- limpeza de campos;
- abas e acordeões;
- filtros locais;
- modais;
- downloads locais demonstrativos;
- toast ou mensagem de feedback.

Regras:

- Não depender de backend.
- Não executar chamadas externas.
- Como o `app.js` é compartilhado, inicializar cada comportamento somente quando seus elementos existirem na página atual.
- Confirmar que cada seletor usado existe em pelo menos uma página HTML.
- Confirmar que o JavaScript passa em `node --check` quando Node.js estiver disponível.
- Se Node.js não estiver disponível, validar a sintaxe do `app.js` com o parser JavaScript disponível no ambiente ou registrar em `RISK-REVIEW.md` que a sintaxe não foi verificada por execução.
- Ao gerar JavaScript por Python, usar strings raw ou escaping correto para regex como `\D` e `\d`, evitando warnings de escape na etapa geradora.

### 8. Criar README

Documentar:

- objetivo;
- estrutura;
- mapa de navegação (ordem, imagem de origem, arquivo gerado, objeto que abre a próxima e tipo);
- execução;
- funcionalidades;
- dados simulados;
- ausência de backend;
- limitações de fidelidade e resolução dos assets;
- compatibilidade esperada dos recursos CSS usados.

### 9. Validar estrutura e links

Executar `scripts/validate_project.py <pasta>` sobre a pasta do projeto. A validação do ZIP ocorre na etapa 12, após a compactação.

Se `scripts/validate_project.py` não existir ou não puder ser executado, informar ao usuário, não declarar a validação como concluída e registrar a falha no resumo da validação.

Checklist de validação (pasta na etapa 9; itens 12 e 13 somente no ZIP, na etapa 12):

1. arquivos obrigatórios;
2. IDs duplicados em cada página;
3. referências `src` e `href`, inclusive links entre páginas;
4. âncoras internas e âncoras em outras páginas;
5. páginas não alcançáveis a partir de `index.html` (aviso);
6. URLs de assets no CSS;
7. seletores simples de ID usados no JavaScript;
8. sintaxe JavaScript;
9. integridade e dimensões das imagens;
10. presença de `meta viewport` e media queries;
11. ausência de caminhos absolutos locais;
12. integridade do ZIP;
13. ausência de arquivos temporários no ZIP.

### 10. Revisar arquivos com maior risco de erro

Após a validação automática, executar uma revisão dirigida e registrar o resultado em `RISK-REVIEW.md` dentro do projeto.

#### Risco alto: `assets/js/app.js`

Verificar:

- sintaxe;
- seletores sem elementos correspondentes;
- listeners duplicados;
- acesso a elementos nulos;
- regex e escapes;
- manipulação incorreta de `hidden`, `aria-expanded` e classes;
- downloads e modais;
- dependências externas acidentais.

#### Risco alto: páginas HTML

Verificar em `index.html` e em cada `tela-NN-<nome>.html`:

- objeto de navegação de cada tela conforme o mapa confirmado;
- tags não fechadas;
- IDs duplicados;
- labels e campos;
- links internos quebrados;
- caminhos de assets;
- ordem de carregamento do JavaScript;
- semântica e acessibilidade básica.

#### Risco médio: `assets/css/styles.css`

Verificar:

- `url(...)` quebrados;
- overflow horizontal;
- breakpoints ausentes ou conflitantes;
- contraste e foco;
- regras rígidas incompatíveis com celular;
- compatibilidade de recursos como `conic-gradient`;
- imagens esticadas ou pixelizadas.

#### Risco médio: assets de imagem

Verificar:

- corrupção;
- formato real versus extensão;
- assets de imagem com menos de 2x a dimensão de exibição prevista no CSS (considerando densidade 2x);
- proporção;
- peso excessivo;
- cortes com textos ou bordas indesejadas.

#### Risco baixo: README e empacotamento

Verificar:

- instruções corretas;
- ausência de segredos;
- arquivos temporários;
- nível extra de diretório no ZIP;
- nome final coerente.

### 11. Classificar e corrigir riscos

Classificar cada achado conforme a tabela abaixo, que é a referência única para níveis de risco:

| Nível | Escopo | Ação obrigatória |
|---|---|---|
| **Alto** | Impede execução, quebra navegação ou produz erro de JavaScript. | Corrigir automaticamente e revalidar. Após no máximo 3 ciclos de correção e validação, se persistir, não gerar o ZIP final; informar ao usuário o arquivo e o erro, e registrar o achado em `RISK-REVIEW.md`. |
| **Médio** | Prejudica responsividade, compatibilidade, acessibilidade ou qualidade visual. | Corrigir automaticamente e revalidar. Se persistir após 3 ciclos, registrar em `RISK-REVIEW.md` e no README. |
| **Baixo** | Documentação, nomenclatura ou melhoria não bloqueante. | Registrar em `RISK-REVIEW.md`; corrigir quando trivial. |

Executar novamente toda a checklist da etapa 9 após cada correção relevante.

### 12. Compactar e verificar

- Nome padrão: `<nome-da-tela>-Responsiva.zip`, onde `<nome-da-tela>` é o nome do arquivo da primeira imagem sem extensão, em minúsculas, com espaços e caracteres especiais substituídos por hífen.
- Não incluir a pasta temporária como nível extra.
- Após a criação, executar `scripts/validate_project.py <zip>` e conferir toda a checklist da etapa 9, incluindo os itens 12 e 13.
- Manter no diretório de entrega somente o ZIP solicitado.

## Critérios de aceite

- Checklist de validação da etapa 9 aprovada na pasta e no ZIP.
- Uma página (ou estado confirmado) para cada imagem informada.
- Navegação completa da imagem 1 até a imagem N pelos objetos confirmados.
- Layout responsivo.
- `RISK-REVIEW.md` incluído.
- Nenhum risco alto pendente, conforme a tabela da etapa 11.

## Resposta final

Responder objetivamente com:

1. link do ZIP;
2. mapa de navegação gerado;
3. conteúdo principal;
4. funcionalidades;
5. resumo da validação;
6. riscos ou limitações remanescentes.
