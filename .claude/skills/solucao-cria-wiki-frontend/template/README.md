# __PORTAL_TITLE__ · Wiki documental

Portal Angular que publica a documentação SDD (Markdown, diagramas Mermaid, DDL e textos legados) das aplicações configuradas em [wiki.config.json](wiki.config.json).

## Configuração

O arquivo `wiki.config.json` é a única fonte das aplicações, camadas e rótulos do menu, lida pelo indexador e pela interface:

| Campo | Uso |
| --- | --- |
| `portalTitle`, `organization`, `subtitle`, `brandMark` | Marca exibida na barra lateral |
| `menu.group`, `menu.subgroup` | Rótulos do menu (ex.: Comunidades › Programas Sociais) |
| `applications[]` | `id` (URL `#app=`), `label`, `source` (pasta de documentação na raiz) e `base` (`""` na primeira, `"<id>/"` nas demais) |
| `layers[]` | Subpastas de cada `source` (ex.: legado, frontend, backend). A primeira é a camada padrão |

## Conteúdo

As pastas de documentação (`source`) não fazem parte do scaffold. Copie-as para a raiz do projeto no formato `<source>/<camada>/...` e gere o catálogo:

```powershell
npm run index:content
```

O indexador gera `public/<base><camada>/catalog.json`, `link-report.json` e `content/`. A primeira aplicação é publicada na raiz de `public/`.

## Comandos

| Comando | Descrição |
| --- | --- |
| `npm start` | Indexa e serve em http://localhost:__DEV_PORT__/ |
| `npm run build` | Indexa e gera `dist/` (produção) |
| `npm test` | Testes Angular + indexador com cobertura (mínimo 80%) |
| `npm run test:index` | Somente testes do indexador |

Requer Node.js 22.6 ou superior (`--experimental-strip-types`) e npm 11.8.0 (`packageManager`).

## Codificação dos textos legados

Arquivos são lidos como UTF-8 estrito. Se inválidos, são decodificados como EBCDIC IBM-1047 (registros fixos de 80 colunas, sem CR/LF, com ao menos 20% de espaços `0x40`, como fontes CA GEN exportadas do mainframe) ou, caso contrário, como Windows-1252.

## Qualidade e pipeline

| Artefato | Origem | Uso |
| --- | --- | --- |
| `coverage/lcov.info` | `npm test` (v8, mínimo de 80%) | `sonar.javascript.lcov.reportPaths` |
| `reports/sonar-report.xml` | `npm test` (`vitest-sonar-reporter`) | `sonar.testExecutionReportPaths` |
| `dist/` | `npm run build` | Empacotado e publicado pelo S2I (`.s2i/bin/assemble` move `dist/*` para a raiz do NGINX) |

Os scripts `.s2i/bin/*` devem permanecer com fim de linha LF (garantido por `.gitattributes`).

Angular 19 teve o fim do LTS em maio de 2026 e não recebe mais correções de segurança; planeje a atualização de major conforme o calendário oficial (https://angular.dev/reference/releases).
