# Requirements: Conexão TLS com o PostgreSQL na fonte do Motor ETL

> Identificador: `002-tls-postgres`
> Data: `2026-12-19`
> Pasta da extração solucao: `_cegab_rs/` (cenário greenfield: PRD, specs SDD e o adendo vigente da feature 001)
> Confidência: 🟢 CONFIRMADO, 🟡 INFERIDO, 🔴 LACUNA / DÚVIDA

## 1. Resumo executivo

Esta feature faz a fonte PostgreSQL do Motor ETL conectar-se ao banco de origem por TLS (Transport Layer Security, a criptografia de canal usada pelo PostgreSQL). Hoje toda conexão trafega em texto puro, inclusive credenciais e dados pessoais sujeitos à LGPD. Para o Engenheiro de Dados, a carga noturna passa a ser segura por padrão: o canal é criptografado e o servidor tem a identidade verificada, sem configuração extra quando o banco já oferece TLS. O MVP só é considerado entregue com esta feature, por decisão registrada na feature 001.

## 2. Contexto a partir do legado

Cenário greenfield: não há extração de sistema legado. A ancoragem é feita no PRD, nas specs SDD, no adendo vigente da feature 001 e no código da fonte PostgreSQL, que existia antes do ciclo forward.

| Fonte | Trecho relevante | Confidência |
|-------|------------------|-------------|
| `_cegab_rs/addenda/001-mvp-motor-etl.md#impacto-por-artefato-da-extração` | A conexão com o PostgreSQL ainda é sem TLS; o TLS vem na feature `002-tls-postgres`, sem a qual o MVP não é entregue | 🟡 |
| `_cegab_rs/addenda/001-mvp-motor-etl.md#resumo-da-entrega` | Colunas pessoais (`cpf`, `email`, `telefone`) são mascaradas antes da escrita, mas viajam em claro entre o banco e o motor | 🟡 |
| `_cegab_rs/prd.md#6-restrições` | Mínimo de dependências externas; máquina-alvo de 6 GB e 4 vCPUs | 🟡 |
| `_cegab_rs/prd.md#7-dependências-externas` | O banco PostgreSQL de origem é acessado pela rede; a CI testa contra o PostgreSQL 16 | 🟡 |
| `_cegab_rs/sdd/config-yaml.md#rf-10` | A senha da URL é mascarada em todo `Debug`, log e erro | 🟡 |
| `_cegab_rs/sdd/cli.md#ec-02` | Falha de conexão no planejamento sai com código 3 e `erro: fonte 'postgres': <causa>`, com a URL mascarada | 🟡 |
| `_solucao_forward/001-mvp-motor-etl/requisitos.md#rn-06` | Credenciais vêm de variáveis de ambiente e nunca aparecem em logs, saídas ou erros | 🟡 |
| `_solucao_forward/001-mvp-motor-etl/roadmap.md#riscos` | R-04: a conexão sem TLS é risco alto (LGPD); até a correção, só rede interna | 🟡 |
| `_solucao_forward/001-mvp-motor-etl/actions.md#notas-de-execução` | A mensagem de conexão recusada é só `error connecting to server`, sem a causa | 🟢 |
| `crates/etl-sources/src/postgres/mod.rs` (código existente, função `connect`) | Toda conexão (schema, limites das partições e leitura de cada partição) é aberta sem TLS | 🟢 |

## 3. Personas e cenários de uso

| Persona | Objetivo | Cenário-chave |
|---------|----------|---------------|
| Engenheiro de Dados (`_cegab_rs/personas.md`) | Rodar a carga noturna sem expor credenciais nem dados pessoais na rede | Aponta a pipeline para um banco com TLS, roda `etl validate`, vê no resumo que a conexão é criptografada e verificada, e agenda `etl run` |
| Responsável pela segurança ou DBA (ator inferido) | Garantir que nenhuma carga leia dados de produção em texto puro | Desliga as conexões sem TLS no servidor e confirma que as cargas continuam rodando, ou falham com motivo claro |
| Agendador da carga noturna (ator técnico) | Distinguir falha de TLS de erro de configuração | Recebe código 3 quando o certificado do servidor não é aceito e código 2 quando a configuração TLS do YAML é inválida |

## 4. Regras de negócio novas ou alteradas

1. **RN-01:** A conexão com o banco de origem é criptografada por padrão. Sem configuração TLS no YAML, o motor exige TLS e verifica o certificado do servidor; não há queda silenciosa para texto puro. 🟡
   - Origem: risco R-04 da feature 001 e decisão do usuário de incluir TLS no MVP
   - Tipo: nova (altera o comportamento existente, que conecta sempre sem TLS)
   - Existem só dois modos: o padrão (TLS obrigatório, com verificação do certificado e do nome do servidor) e o "sem TLS" declarado no YAML (RN-03). Não há modo de TLS sem verificação nem de tentativa com queda para texto puro (Esclarecimentos, sessão 2026-12-19).
2. **RN-02:** Verificar o servidor significa aceitar só um certificado válido no prazo, emitido por uma autoridade certificadora (CA) confiável e com nome igual ao host da URL. 🟡
   - Tipo: nova
   - As CAs confiáveis são um conjunto de CAs públicas embutido no binário, independente do sistema operacional, mais as do arquivo PEM opcional declarado no YAML (RF-04). O repositório de certificados do sistema operacional não é consultado (Esclarecimentos, sessão 2026-12-19).
3. **RN-03:** Conectar sem TLS só é possível com declaração explícita no YAML da pipeline e gera aviso em toda validação e execução. 🟡
   - Tipo: nova
4. **RN-04:** Todas as conexões de uma mesma execução seguem a mesma política TLS: a consulta de schema, a de limites das partições e a leitura de cada partição. 🟡
   - Tipo: nova
5. **RN-05:** A RN-06 da feature 001 continua valendo: nenhuma configuração ou mensagem de TLS expõe a senha da URL ou o conteúdo de chaves privadas. 🟡
   - Origem: `_solucao_forward/001-mvp-motor-etl/requisitos.md#rn-06`
   - Tipo: alterada (estendida às mensagens de TLS)

## 5. Requisitos Funcionais

| ID | Requisito | Prioridade | Critério de aceite | Confidência |
|----|-----------|------------|--------------------|-------------|
| RF-01 | O sistema deve conectar-se por TLS, sem configuração adicional, a um servidor que ofereça TLS com certificado verificável (RN-01, RN-02) | Must | Com um servidor de certificado válido e YAML sem bloco TLS, `etl run` conclui e o log de início indica conexão criptografada e verificada | 🟡 |
| RF-02 | O sistema deve recusar a conexão, no modo padrão, quando o servidor não oferecer TLS | Must | Com um servidor sem TLS e YAML sem bloco TLS, `etl validate` sai com código 3 e a mensagem diz que o servidor não aceitou TLS e como declarar a conexão sem TLS | 🟡 |
| RF-03 | O sistema deve recusar o servidor cujo certificado esteja vencido, venha de CA não confiável ou tenha nome diferente do host da URL | Must | Para cada um dos três casos, `etl validate` sai com código 3 e a mensagem cita o motivo (vencido, CA não confiável, nome divergente) | 🟡 |
| RF-04 | O sistema deve aceitar, no YAML, um arquivo opcional de CA adicional no formato PEM (texto com o certificado em base64), com caminho relativo ao diretório do YAML, somando suas CAs ao conjunto embutido (RN-02) | Should | Com um servidor de certificado emitido por CA interna e o arquivo dessa CA declarado, `etl run` conclui; sem o arquivo, falha com código 3 (RF-03) | 🟡 |
| RF-05 | O sistema deve falhar na validação, com código 2 e antes de abrir conexão, quando o arquivo de CA declarado não existir, não puder ser lido ou não contiver certificado válido | Must | Arquivo de CA inexistente: `etl validate` sai com código 2, citando o campo e o caminho | 🟡 |
| RF-06 | O sistema deve permitir declarar no YAML a conexão sem TLS, para bancos de teste ou redes isoladas, e emitir um aviso em `validate` e `run` quando ela for usada (RN-03) | Must | Com a conexão sem TLS declarada, a carga roda contra um servidor sem TLS e o stderr traz um aviso de conexão sem criptografia | 🟡 |
| RF-07 | O sistema deve aplicar a mesma política TLS a todas as conexões da execução (RN-04) | Must | Com um servidor que exige TLS e recusa texto puro, uma carga com 16 partições conclui; nenhuma conexão sem TLS chega ao servidor | 🟡 |
| RF-08 | O sistema deve recusar, com código 2, uma URL que traga parâmetros de TLS próprios do PostgreSQL (como `sslmode`), indicando o bloco do YAML que os substitui | Should | URL com `?sslmode=disable`: `etl validate` sai com código 2 e cita o campo do YAML que configura o TLS | 🟡 |
| RF-09 | O sistema deve mostrar no resumo do `etl validate`, em texto e em JSON, o modo TLS e o arquivo de CA em uso | Should | `etl validate --format json` traz o modo TLS e o caminho da CA (ou nulo) no objeto `execution` ou em um objeto próprio da fonte | 🟡 |
| RF-10 | O sistema deve registrar no log de início de `etl run` o modo TLS efetivo, sem senhas nem conteúdo de certificados | Must | A primeira linha de log de uma carga com TLS contém o modo TLS e não contém a senha da URL | 🟡 |
| RF-11 | O sistema deve incluir na mensagem de falha de conexão a causa reportada pelo servidor ou pela rede (conexão recusada, tempo esgotado, autenticação, TLS), com a senha trocada por `***` | Must | Com o banco desligado, a mensagem diz que a conexão foi recusada, com host e porta; com a senha errada, diz que a autenticação falhou; em nenhum caso a senha aparece | 🟢 |
| RF-12 | Autenticação mútua (mTLS, em que o motor também apresenta um certificado ao servidor) fica fora desta feature e é registrada como evolução | Won't | Nenhum banco de origem exige certificado de cliente (Esclarecimentos, sessão 2026-12-19); o YAML não aceita campos de certificado de cliente | 🟡 |

## 6. Requisitos Não Funcionais

| Tipo | Requisito | Evidência ou justificativa | Confidência |
|------|-----------|----------------------------|-------------|
| Segurança | Só TLS 1.2 ou superior é aceito; versões anteriores falham na conexão | Versões anteriores ao TLS 1.2 são consideradas inseguras; requisito de segurança da LGPD (R-04 da 001) | 🟡 |
| Segurança | Nenhuma senha da URL ou chave privada aparece em logs, stdout, stderr ou `Debug` (RN-05) | `_solucao_forward/001-mvp-motor-etl/requisitos.md#rn-06` | 🟡 |
| Desempenho | Não há limite próprio para a perda de vazão causada pelo TLS; vale a meta de menos de 4 h da carga de referência, medida com TLS ligado no benchmark de homologação | Decisão do usuário (Esclarecimentos, sessão 2026-12-19); meta em `_cegab_rs/prd.md#3-métricas-de-sucesso` | 🟡 |
| Implantação | O binário `etl` não exige biblioteca de criptografia nem repositório de certificados instalados à parte no sistema operacional da máquina-alvo | Restrição de mínimo de dependências externas (`_cegab_rs/prd.md#6-restrições`); conjunto de CAs embutido (RN-02) | 🟡 |
| Compatibilidade | A conexão TLS funciona com o PostgreSQL 16 usado na CI | `_cegab_rs/prd.md#7-dependências-externas` | 🟡 |
| Observabilidade | O modo TLS efetivo aparece no log de início e no resumo do `validate` (RF-09, RF-10) | Permite ao responsável pela segurança auditar as cargas | 🟡 |
| Testabilidade | Os testes existentes rodam com a conexão declarada como sem TLS contra o PostgreSQL da CI. Os testes automatizados do caminho com TLS só rodam quando a variável `ETL_TEST_PG_TLS_URL` (URL de um servidor com TLS, com o arquivo da CA em variável própria quando ela não for pública) estiver definida, e se pulam caso contrário; o `.github/workflows/ci.yml` não muda nesta feature | O serviço PostgreSQL da CI não oferece TLS; decisão do usuário (Esclarecimentos, sessão 2026-12-19) | 🟡 |

## 7. Critérios de Aceitação

```gherkin
Cenário: TLS verificado por padrão (RF-01, RF-10)
  Dado um servidor PostgreSQL com certificado válido emitido por CA confiável
  E um YAML sem configuração TLS
  Quando o Engenheiro de Dados roda "etl run"
  Então a carga conclui com código 0
  E o log de início informa conexão criptografada com certificado verificado

Cenário: Servidor sem TLS no modo padrão (RF-02)
  Dado um servidor PostgreSQL que não oferece TLS
  E um YAML sem configuração TLS
  Quando o Engenheiro de Dados roda "etl validate"
  Então o código de saída é 3
  E a mensagem diz que o servidor não aceitou TLS e como declarar a conexão sem TLS

Cenário: Certificado não aceito (RF-03)
  Dado um servidor com certificado vencido, ou de CA não confiável, ou com nome diferente do host da URL
  Quando o Engenheiro de Dados roda "etl validate"
  Então o código de saída é 3
  E a mensagem cita o motivo da recusa

Cenário: CA interna declarada (RF-04)
  Dado um servidor com certificado emitido pela CA interna da empresa
  E o arquivo PEM dessa CA declarado no YAML com caminho relativo
  Quando o Engenheiro de Dados roda "etl run"
  Então a carga conclui com código 0

Cenário: Arquivo de CA inválido (RF-05)
  Dado um YAML que declara um arquivo de CA inexistente
  Quando o Engenheiro de Dados roda "etl validate"
  Então o código de saída é 2
  E a mensagem cita o campo e o caminho do arquivo
  E nenhuma conexão é aberta

Cenário: Conexão sem TLS declarada (RF-06)
  Dado um banco de teste sem TLS
  E um YAML que declara a conexão sem TLS
  Quando o Engenheiro de Dados roda "etl run"
  Então a carga conclui com código 0
  E o stderr traz um aviso de conexão sem criptografia

Cenário: Mesma política em todas as conexões (RF-07)
  Dado um servidor que recusa conexões sem TLS
  E uma pipeline com 16 partições
  Quando o Engenheiro de Dados roda "etl run"
  Então a carga conclui com código 0
  E o servidor não registra nenhuma tentativa de conexão sem TLS

Cenário: Parâmetro TLS na URL (RF-08)
  Dado uma URL com "?sslmode=disable"
  Quando o Engenheiro de Dados roda "etl validate"
  Então o código de saída é 2
  E a mensagem indica o campo do YAML que configura o TLS

Cenário: Modo TLS no resumo (RF-09)
  Dado um YAML válido com arquivo de CA declarado
  Quando o Engenheiro de Dados roda "etl validate --format json"
  Então o JSON traz o modo TLS e o caminho do arquivo de CA

Cenário: Causa da falha de conexão (RF-11)
  Dado um banco desligado, ou uma senha errada
  Quando o Engenheiro de Dados roda "etl validate"
  Então o código de saída é 3
  E a mensagem diz "conexão recusada" com host e porta, ou "autenticação falhou"
  E a senha não aparece em stdout nem em stderr
```

## 8. Prioridade MoSCoW

| Item | MoSCoW | Justificativa |
|------|--------|---------------|
| RF-01 a RF-03 | Must | Núcleo da feature: canal criptografado e servidor verificado (R-04 da 001, LGPD) |
| RF-05, RF-06, RF-07 | Must | Configuração inválida falha cedo; testes e redes isoladas continuam possíveis; nenhuma conexão escapa da política |
| RF-10, RF-11 | Must | Auditoria do modo TLS e diagnóstico de falhas de conexão, lacuna detectada na 001 |
| RF-04, RF-08, RF-09 | Should | CA interna é comum em ambiente corporativo, mas a carga funciona sem ela quando o certificado é público |
| RF-12 | Won't | Nenhum banco de origem exige certificado de cliente; mTLS fica como evolução |
| RNF de desempenho | Must | Sem limite próprio: vale a meta de 4 h do PRD, medida com TLS no benchmark |
| RNF de implantação | Must | Restrição do PRD de mínimo de dependências externas |

## 9. Esclarecimentos

### Sessão 2026-12-19

- **Q:** Quais modos TLS devem existir além do padrão (TLS obrigatório com verificação do certificado e do nome)?
  **R:** Só o padrão e o "sem TLS" declarado no YAML (opção a). Registrado em RN-01.
- **Q:** Algum banco de origem exige certificado de cliente (mTLS)?
  **R:** Não; mTLS fica registrado como evolução, fora do escopo (opção a). Registrado em RF-12 como Won't.
- **Q:** De onde vêm as autoridades certificadoras (CAs) confiáveis?
  **R:** Conjunto embutido no binário, independente do sistema, mais o arquivo PEM opcional no YAML (opção b). Registrado em RN-02, RF-04 e no RNF de implantação.
- **Q:** Qual perda de vazão de leitura com TLS é aceitável, frente à leitura sem TLS?
  **R:** Sem limite próprio; vale só a meta de menos de 4 h da carga (opção c). Registrado no RNF de desempenho.
- **Q:** Como testar o caminho com TLS no CI?
  **R:** Testes automatizados que só rodam se `ETL_TEST_PG_TLS_URL` estiver definida, sem mudar o `ci.yml` agora (opção c). Registrado no RNF de testabilidade.

## 10. Lacunas

Nenhuma lacuna pendente. L-1, L-2 e L-3 foram resolvidas na sessão de 2026-12-19 (ver Esclarecimentos).

## 11. Histórico de alterações

| Data | Alteração | Autor |
|------|-----------|-------|
| 2026-12-19 | Versão inicial gerada por `/solucao-requisitos` | solucao |
| 2026-12-19 | `/solucao-clarificar`: 5 respostas integradas; L-1 a L-3 resolvidas; RF-12 (mTLS) passa a Won't; RNFs de desempenho e testabilidade definidos | solucao |
