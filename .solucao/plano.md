# Plano de Exploração — cegab-rs

> Criado pelo Solucao em 2026-12-17
> Marque cada tarefa com ✅ quando concluída.
> Você pode editar este plano antes de iniciar: adicione, remova ou reordene tarefas conforme necessário.

---

## Fase 1: Reconhecimento 🔍

- [ ] **Observador** — Mapeamento de estrutura de pastas e tecnologias
- [ ] **Observador** — Análise de dependências e gerenciadores de pacotes
- [ ] **Observador** — Identificação de entry points, CI/CD e configurações

## Decisão de organização das specs 🗂️

> Entre o Observador e o Arqueólogo, o Solucao pergunta como você quer organizar as specs (por módulo, caso de uso, endpoint, híbrida, por features ou customizada). A escolha fica persistida em `.solucao/config.toml` na seção `[specs]` e não será reperguntada em execuções futuras. Para reapresentar o menu, remova manualmente a seção.

## Fase 2: Escavação 🏗️

> O Solucao preenche esta seção com os módulos reais após o Observador concluir o reconhecimento.

- [ ] **Arqueólogo** — Análise dos módulos identificados pelo Observador

## Fase 3: Interpretação 🧠

- [ ] **Detetive** — Arqueologia Git e ADRs retroativos
- [ ] **Detetive** — Regras de negócio implícitas e máquinas de estado
- [ ] **Detetive** — Matriz de permissões (RBAC/ACL)
- [ ] **Arquiteto** — Diagramas C4 (Contexto, Containers, Componentes)
- [ ] **Arquiteto** — ERD completo e integrações externas
- [ ] **Arquiteto** — Spec Impact Matrix

## Fase 4: Geração 📝

- [ ] **Escritor** — Specs SDD por componente
- [ ] **Escritor** — OpenAPI (se aplicável)
- [ ] **Escritor** — User Stories (se aplicável)
- [ ] **Escritor** — Code/Spec Matrix

## Fase 5: Revisão ✅

- [ ] **Revisor** — Revisão cruzada de specs
- [ ] **Revisor** — Resolução de lacunas com o usuário
- [ ] **Revisor** — Relatório de confiança final

---

## Agentes Independentes

> Execute estes agentes quando os recursos estiverem disponíveis — podem rodar em qualquer fase.

- [ ] **Visor** — Análise de interface via screenshots
- [ ] **Data Master** — Análise completa do banco de dados
- [ ] **Design System** — Extração de tokens de design
- [ ] **Tracer** — Análise dinâmica (requer sistema acessível)

---

## Próximo passo

Após o Time de Descoberta concluir e o `_solucao_sdd/` estar populado, você pode disparar um dos fluxos seguintes:

- `/solucao-migrar`: orquestrador do **Time de Migração** (Consultor de Paradigma → Curador → Estrategista → Designer → Tradutor de Tela → Inspetor). Gera as specs do sistema novo. Saída em `_solucao_sdd/migration/` e `_solucao_sdd/screens/`.
- `/solucao-reconstrutor`: gera plano bottom-up para reimplementar o software a partir das specs do legado (uma tarefa por sessão).
