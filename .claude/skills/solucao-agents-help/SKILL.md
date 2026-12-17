---
name: solucao-agents-help
description: >-
  Guia de referência dos agentes e times que compõem o framework Solucao. Apresenta, por meio de analogias didáticas, a finalidade, as responsabilidades e os cenários de uso de cada agente: orquestrador Solucao, Observador, Soul Extractor, Archaeologist, Detective, Architect, Writer, Reviewer, Visor, Data Master, Design System e Solucao New. Também expõe o menu de comandos por objetivo (análise de legado, projeto novo, implementação, migração, documentação visual, Corporate Stack, Pricing e Translators) e a sequência recomendada de execução. Assim, orienta o usuário na escolha do agente adequado a cada etapa. Reproduz o conteúdo do guia na íntegra, sem resumos nem alterações. Deve ser acionada quando o usuário informar "/solucao-agents-help" ou perguntar qual agente usar, para que serve um agente, como os agentes se relacionam ou qual é a ordem correta de execução no Solucao.
license: MIT
compatibility: Claude Code, Codex, Cursor, Gemini CLI e demais agentes compatíveis com Agent Skills.
metadata:
  author: cildefonso
  version: "1.0.0"
  framework: solucao
  role: help
---

Apresente exatamente o texto abaixo, sem alterações, sem resumir.

---

# Agentes do Solucao — guia com analogias

O Solucao é um time de especialistas. Cada agente faz uma coisa só — e faz bem.

---

## Menu principal

| O que você quer fazer? | Comando | Time |
|---|---|---|
| Descobrir e documentar um sistema legado | `/solucao` | Solucao Agents Core |
| Criar um projeto novo a partir de uma ideia | `/solucao-novo` | Code New Project Agents |
| Implementar ou evoluir código a partir das specs | `/solucao-enviar` | Code Forward Agents |
| Planejar a migração de um legado | `/solucao-migrar` | Agentes de Migração |
| Gerar um mini-site visual da documentação | `/solucao-documentos` | Documentation Agents |
| Criar ou evoluir frontend Angular / microsserviço Quarkus corporativo | `/solucao-frontend-angular-atual`, `/solucao-microservice-quarkus` | Corporate Stack |
| Entender qual agente usar | `/solucao-agents-help` | Guia de agentes |

Os times de Pricing e Translators têm comandos especializados. Use `/solucao-perfil-precificacao`, `/solucao-fins-precificacao`, `/solucao-estimativa-preco` ou `/solucao-n8n` conforme a necessidade.

O time Corporate Stack é acionado diretamente pela skill desejada: Angular (`/solucao-frontend-angular-atual`, `/solucao-frontend-angular-incremental`, `/solucao-frontend-angular-migracao`, `/solucao-criar-pop-ups-funcionalidade`, `/solucao-implementar-acao-botao-com-redirecionamento`), Quarkus (`/solucao-microservice-quarkus`, `/solucao-incremental-quarkus-microservice`), Postman (`/solucao-endpoint-postman`, `/solucao-endpoint-incremental-postman`), telas a partir de imagens (`/solucao-imagem-responsiva-web`, `/solucao-multi-imagens-responsiva-web`) e segurança (`/solucao-auditoria-codigo`).

---

## 🆕 Solucao New — o fundador de produto
**Comando:** `/solucao-novo`

O fundador começa com uma ideia ainda bruta, investiga o problema, entende para quem o produto existe, consolida um PRD e transforma tudo em especificações prontas para implementação.

> Use o Solucao New para projetos greenfield. Ele conduz `Idealizador → Pesquisador → Desenhista Técnico → Spec SDD` e entrega o resultado ao `/solucao-enviar`.

---

## 🎼 Solucao — orquestrador central
**Comando:** `/solucao`

Um regente de orquestra não toca nenhum instrumento. Ele conhece a partitura inteira e diz quem entra quando, em que ordem, em que ritmo. Sem ele, cada músico tocaria sua parte sem se conectar com os outros.

> Use o Solucao para iniciar ou retomar a análise completa. Ele cuida da sequência por você.

---

## 🗺️ Observador — o corretor de imóveis
**Comando:** `/solucao-explorador`

O corretor faz o primeiro tour no imóvel. Não abre gavetas, não lê documentos, não mexe em nada. Só mapeia: quantos cômodos, qual o bairro, que instalações existem, qual o estado geral.

> Use o Observador no começo. Ele gera o inventário do projeto — linguagens, frameworks, módulos, dependências — sem entrar no código.

---

## 🧬 Soul Extractor: o biógrafo expresso
**Comando:** `/solucao-extracao-parte-principal`

O biógrafo expresso visita o personagem, lê as anotações do corretor (Observador), folheia rapidamente alguns álbuns de família e o histórico de cartas (git log), e produz uma biografia de uma página: quem é, o que faz, e as decisões fundadoras que moldaram a vida toda. Não é a história completa, é a alma destilada.

> Use o Soul Extractor logo após o Observador, quando quiser uma síntese executiva do sistema (propósito, entidades centrais e decisões fundadoras) numa única Spec, sem esperar todo o pipeline. Não substitui Arqueólogo nem Detetive.

---

## ⛏️ Arqueólogo — o escavador
**Comando:** `/solucao-arqueologo`

O arqueólogo escava o terreno com paciência, camada por camada. Cataloga cada artefato encontrado: tamanho, material, localização, forma. Ele não interpreta a civilização, só descreve com precisão o que está lá.

> Use o Arqueólogo para analisar o código módulo a módulo. Ele extrai funções, algoritmos, estruturas de dados e fluxos de controle. **Roda um módulo por sessão** para economizar tokens.

---

## 🔍 Detetive — o Sherlock Holmes
**Comando:** `/solucao-detetive`

Sherlock Holmes chega depois do arqueólogo. Olha para os artefatos catalogados e pergunta: *"Mas por que isso está aqui? Quem colocou? O que isso revela sobre quem viveu aqui?"* Ele não escava. Ele interpreta.

> Use o Detetive após o Arqueólogo. Ele extrai regras de negócio implícitas, lê o histórico git como um diário e reconstrói decisões que ninguém documentou.

---

## 📐 Arquiteto — o cartógrafo
**Comando:** `/solucao-arquiteto`

O cartógrafo visita um território e produz mapas formais: planta baixa, mapa de elevação, planta estrutural. Alguém que nunca pisou lá consegue entender tudo olhando para os mapas.

> Use o Arquiteto após o Detetive. Ele sintetiza tudo em diagramas C4, ERD completo e mapa de integrações.

---

## 📝 Escritor — o tabelião
**Comando:** `/solucao-escritor`

O tabelião transforma o que foi descoberto em contratos formais, precisos e rastreáveis. Cada cláusula tem grau de certeza declarado. O documento vale como contrato: um agente de IA pode reimplementar o sistema a partir dele.

> Use o Escritor após o Arquiteto. Ele gera as specs SDD, OpenAPI e user stories com rastreabilidade de código.

---

## ⚖️ Avaliador — o revisor de specs
**Comando:** `/solucao-avaliador`

O Avaliador pega os contratos do Escritor e tenta furar: *"Isso é contradição. Esse ponto não tem prova. Essa regra some se o usuário fizer X."* Ele não quer destruir, quer garantir que o que ficou de pé seja sólido.

> Use o Avaliador após o Escritor. Ele revisa criticamente as specs, reclassifica confiança e levanta perguntas para validação humana.

---

## 🖼️ Visor — o ilustrador forense
**Comando:** `/solucao-visor`

O ilustrador forense trabalha só com imagens. Recebe screenshots do sistema e reconstrói fielmente a interface: telas, formulários, fluxos de navegação. Não precisa que o sistema esteja rodando — só das fotos.

> Use o Visor quando tiver screenshots disponíveis. Ele documenta a UI sem precisar de acesso ao sistema.

---

## 🗄️ Data Master — o geólogo
**Comando:** `/solucao-data-master`

O geólogo mapeia o subsolo — a camada que ninguém vê mas que sustenta tudo. Tabelas, relacionamentos, constraints, triggers, procedures. A fundação invisível sobre a qual a aplicação está construída.

> Use o Data Master quando houver DDL, migrations ou modelos ORM disponíveis. Ele documenta o banco completamente.

---

## 🎨 Design System — o estilista
**Comando:** `/solucao-sistema-design`

O estilista cataloga o guarda-roupa: paleta de cores, tipografia, espaçamentos, tokens de design. As "regras de moda" que governam a aparência do sistema — o que pode e o que não pode ser combinado.

> Use o Design System quando houver arquivos CSS, temas ou screenshots de interface. Ele extrai os tokens visuais do projeto.

---

## Sequência recomendada

```
Projeto legado: /solucao → descoberta e especificações
Projeto novo:   /solucao-novo → PRD e specs → /solucao-enviar
Migração:       /solucao → /solucao-migrar → /solucao-enviar

Pipeline legado manual:
Observador → Arqueólogo (N sessões) → Detetive → Arquiteto → Escritor → Avaliador

Opcionais em qualquer fase:
Soul Extractor · Visor · Data Master · Design System · Solucao Docs
```
