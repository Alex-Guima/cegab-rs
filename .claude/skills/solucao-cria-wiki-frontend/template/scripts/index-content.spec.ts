// @vitest-environment node
import assert from 'node:assert/strict';
import { existsSync } from 'node:fs';
import { mkdtemp, mkdir, readFile, readdir, realpath, rm, symlink, unlink, writeFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { onTestFinished, test } from 'vitest';
import { buildCatalog, categorizeDocument, decodeText, extractHeadings, extractLinks, normalizeText, parseWikiConfig, resolveLink, slugHeading } from './index-content';

test('categorias portuguesas e inglesas', () => {
  const cases = {
    'c4-contexto.md': 'Arquitetura', 'architecture.md': 'Arquitetura',
    'historias-de-usuario/consulta.md': 'Requisitos', 'requirements.md': 'Requisitos',
    'fluxogramas/consulta.md': 'Fluxos', 'state-machines.md': 'Fluxos',
    'dicionario-de-dados.md': 'Dados', 'database/ABEXDB01.ddl': 'Dados',
    'esquema.ddl': 'Dados', 'esquema.DDL': 'Dados',
    'dicionario/guia.md': 'Dados', 'procedures/guia.txt': 'Dados',
    'esquema.ddl.md': 'Documentação', 'pasta.ddl/guia.md': 'Documentação',
    'tarefas-de-Implementacao.md': 'Implementação', 'code-analysis.md': 'Implementação',
    'rastreabilidade/consulta.md': 'Rastreabilidade', 'traceability.md': 'Rastreabilidade',
    'registro-decisao-arquitetural/001.md': 'Decisões', 'decisions/001.md': 'Decisões',
    'CA-GEN/PROGRAMA.TXT': 'Legado', 'legacy/program.txt': 'Legado',
    'lacunas-de-revisao.md': 'Revisão', 'edge-cases.md': 'Revisão', 'leia-me.md': 'Documentação',
  };
  for (const [name, expected] of Object.entries(cases)) {
    const category = categorizeDocument(name);
    assert.equal(typeof category, 'string', name);
    assert.equal(category, expected, name);
  }
});

test('requisitos e fluxos preservam variantes de escrita e prioridade das categorias', () => {
  const cases = {
    'história de usuário.md': 'Requisitos', 'historias/de/usuario.md': 'Requisitos',
    'historias/usuario.md': 'Requisitos', 'historiadeusuario.md': 'Requisitos',
    'user stories.md': 'Requisitos', 'user/stories.md': 'Requisitos',
    'permissions.md': 'Requisitos', 'permissoes.md': 'Requisitos',
    'domain.md': 'Requisitos', 'dominio.md': 'Requisitos',
    'fluxo.md': 'Fluxos', 'flows.md': 'Fluxos', 'workflow.md': 'Fluxos',
    'state machine.md': 'Fluxos', 'state/machine.md': 'Fluxos',
    'máquina de estados.md': 'Fluxos', 'maquinas/de/estados.md': 'Fluxos',
    'maquinaestado.md': 'Fluxos', 'maquinas-estados.md': 'Fluxos',
    'requisitos/fluxogramas.md': 'Requisitos',
    'historias-de-usuario/state-machines.md': 'Requisitos',
    'CA-GEN/historias-de-usuario.md': 'Legado', 'arquitetura/workflow.md': 'Arquitetura',
    'maquinas-de-estados/esquema.ddl': 'Fluxos', 'dominio/dicionario.md': 'Requisitos',
    'workflow/dados.md': 'Fluxos',
  };
  for (const [name, expected] of Object.entries(cases)) assert.equal(categorizeDocument(name), expected, name);
});

test('headings: acentos, duplicatas, colisões, níveis e fences', () => {
  const used = new Map();
  assert.deepEqual(['Ação!', 'Ação!', 'Ação 2', 'Ação!'].map((text) => slugHeading(text, used)), ['acao', 'acao-2', 'acao-2-2', 'acao-3']);
  const text = '# Visão **Geral**\n## Ação\n## Ação\n```md\n# Ignorado\n```\n~~~~\n# Também ignorado\n~~~\n# Ainda ignorado\n~~~~\nTítulo\n======\nSubtítulo\n---------\n### Fim ###\n#sem espaço';
  assert.deepEqual(extractHeadings(text), [
    { id: 'visao-geral', text: 'Visão Geral', level: 1 },
    { id: 'acao', text: 'Ação', level: 2 }, { id: 'acao-2', text: 'Ação', level: 2 },
    { id: 'titulo', text: 'Título', level: 1 }, { id: 'subtitulo', text: 'Subtítulo', level: 2 },
    { id: 'fim', text: 'Fim', level: 3 },
  ]);
  assert.deepEqual(extractHeadings('```\n# Não fechado'), []);
});

test('slugs removem separadores nas extremidades e preservam separadores internos', () => {
  const cases = [
    ['!!!Ação', 'acao'], ['Ação???', 'acao'], ['!!!Ação???', 'acao'],
    ['Árvore — Métrica', 'arvore-metrica'], ['!!!Ação • Benefício???', 'acao-beneficio'],
    ['', 'section'], ['!!!', 'section'],
  ];
  for (const [source, expected] of cases) assert.equal(slugHeading(source), expected, source);
  const used = new Map();
  assert.deepEqual(['!!!', '???'].map((source) => slugHeading(source, used)), ['section', 'section-2']);
});

test('headings Setext consomem apenas o sublinhado e preservam os títulos seguintes', () => {
  const first = { id: 'primeiro', text: 'Primeiro', level: 1 };
  const last = { id: 'fim', text: 'Fim', level: 1 };
  const cases: [string, unknown][] = [
    ['Primeiro\n===\n---\n# Fim', [first, last]],
    ['Primeiro\n---\n===\n# Fim', [{ ...first, level: 2 }, last]],
    ['Primeiro\r\n===\r\nSegundo\r\n---\r\n# Fim', [
      first, { id: 'segundo', text: 'Segundo', level: 2 }, last,
    ]],
    ['Primeiro\n---', [{ ...first, level: 2 }]],
  ];
  for (const [source, expected] of cases) assert.deepEqual(extractHeadings(source), expected, source);
});

test('headings preservam delimitadores, espaços e limpeza de comentários, tags e links', () => {
  const cases: [string, unknown][] = [
    ['   ###\tTítulo ###   ', [{ id: 'titulo', text: 'Título', level: 3 }]],
    ['# Título###', [{ id: 'titulo', text: 'Título', level: 1 }]],
    ['#', [{ id: 'section', text: '', level: 1 }]],
    ['#   ', [{ id: 'section', text: '', level: 1 }]],
    ['####### inválido\n    # indentado\n#sem espaço', []],
    ['# A\rB', []], ['# A\u2028B', []], ['# A\u2029B', []],
    ['# A <!-- oculto --> B <span>C</span> ![D](imagem.png)', [
      { id: 'a-b-c-d', text: 'A B C D', level: 1 },
    ]],
    ['# [texto](destino.md) e [[rótulo](outro.md)', [
      { id: 'texto-e-rotulo', text: 'texto e [rótulo', level: 1 },
    ]],
  ];
  for (const [source, expected] of cases) assert.deepEqual(extractHeadings(source), expected, source);
});

test('UTF-8 estrito e fallback Windows-1252 somente quando inválido', () => {
  assert.equal(decodeText(Buffer.from('Ação — benefício €')), 'Ação — benefício €');
  assert.equal(decodeText(Uint8Array.from([0xef, 0xbb, 0xbf, 0x41])), 'A');
  assert.equal(decodeText(Uint8Array.from([0x41, 0xe7, 0xe3, 0x6f, 0x20, 0x97, 0x20, 0x80])), 'Ação — €');
  assert.equal(decodeText(Buffer.from('\uFFFD')), '\uFFFD');
  assert.equal(normalizeText('AÇÃO e BENEFÍCIO'), 'acao e beneficio');
});

test('decodifica fonte EBCDIC IBM-1047 em registros de 80 colunas', () => {
  const record = (bytes: number[]): number[] => [...bytes, ...new Array<number>(80 - bytes.length).fill(0x40)];
  // "AÇÃO [X]" e "FIM." em IBM-1047.
  const ebcdic = Uint8Array.from([...record([0xc1, 0x68, 0x66, 0xd6, 0x40, 0xad, 0xe7, 0xbd]), ...record([0xc6, 0xc9, 0xd4, 0x4b])]);
  assert.equal(decodeText(ebcdic), 'AÇÃO [X]\nFIM.');
  assert.ok(decodeText(ebcdic.subarray(0, 79)).startsWith('Áhf'));
  assert.ok(decodeText(Uint8Array.from([...record([0xc1, 0x0a]), ...record([0xc6])])).startsWith('Á\n@'));
  assert.equal(decodeText(Uint8Array.from(new Array<number>(80).fill(0xc1))), 'Á'.repeat(80));
});

test('resolução exata, case-insensitive, aliases e basename único no módulo', () => {
  const files = ['Módulo/Guia.md', 'Módulo/c4-contexto.md', 'Módulo/c4-componentes.md',
    'Módulo/CA-GEN/Programa.TXT', 'Módulo/CA-GEN/Imagem (1).png', 'Outro/Guia.md',
    'Módulo/a/duplicado.md', 'Módulo/b/duplicado.md', 'Módulo/fluxogramas/consulta.md'];
  const resolve = (href: string) => resolveLink('Módulo/Guia.md', href, files) as Partial<Record<'via' | 'target' | 'fragment' | 'reason', string>> & { status: string };
  assert.equal(resolve('Guia.md').via, 'exact');
  assert.equal(resolve('GUIA.MD').via, 'case-insensitive');
  assert.equal(resolve('c4-context.md').target, 'Módulo/c4-contexto.md');
  assert.equal(resolve('C4-COMPONENTS.md').target, 'Módulo/c4-componentes.md');
  assert.equal(resolve('flowcharts/consulta.md').target, 'Módulo/fluxogramas/consulta.md');
  assert.equal(resolve('antigo/Programa.txt').via, 'module-basename');
  assert.equal(resolve('CA-GEN/Imagem%20(1).png').target, 'Módulo/CA-GEN/Imagem (1).png');
  assert.equal(resolve('#ação').target, 'Módulo/Guia.md');
  assert.equal(resolve('Guia.md?raw=1#titulo').fragment, 'titulo');
  assert.equal(resolve('duplicado.md').reason, 'ambiguous');
  assert.equal(resolve('../../fora.md').reason, 'outside-source');
  assert.equal(resolve('%ZZ.md').reason, 'invalid-encoding');
  assert.equal(resolve('ausente.md').reason, 'not-found');
  assert.equal(resolve('https://example.com').status, 'external');
  assert.equal(resolve('mailto:teste@example.com').status, 'external');
  assert.equal(resolveLink('Terceiro/index.md', 'Guia.md', files).status, 'broken');
});

test('fallback por basename distingue destino único, ambiguidade e ausência', () => {
  const source = 'Modulo/guia.md';
  const target = 'Modulo/nova/doc.md';
  const resolve = (paths: string[]) => resolveLink(source, 'antiga/doc.md#secao', paths);
  assert.deepEqual(resolve([target]), {
    status: 'resolved', target, via: 'module-basename', fragment: 'secao',
    url: 'content/Modulo/nova/doc.md#secao',
  });
  assert.deepEqual(resolve([target, 'Modulo/outra/doc.md']), { status: 'broken', reason: 'ambiguous' });
  assert.deepEqual(resolve(['Outro/doc.md']), { status: 'broken', reason: 'not-found' });
  assert.deepEqual(resolve([]), { status: 'broken', reason: 'not-found' });
});

test('resolução preserva caminhos relativos, absolutos e referências ao próprio documento', () => {
  const source = 'Módulo/Guia.md';
  const files = [source, 'Módulo/sub/Outro.md', 'Outro/Guia.md'];
  const cases = [
    ['', source], ['?raw=1', source], ['#titulo', source],
    ['sub/Outro.md', 'Módulo/sub/Outro.md'],
    ['/M%C3%B3dulo/sub/Outro.md', 'Módulo/sub/Outro.md'],
    ['sub/../Guia.md', source], ['../Outro/Guia.md', 'Outro/Guia.md'],
  ];
  for (const [href, target] of cases) {
    const result = resolveLink(source, href, files);
    assert.equal(result.status, 'resolved', href);
    if (result.status !== 'resolved') continue;
    assert.equal(result.target, target, href);
    assert.equal(result.via, 'exact', href);
  }
});

test('URLs resolvidas preservam codificação do caminho e fragmentos opcionais', () => {
  const source = 'Módulo/Guia ação.md';
  const baseUrl = 'content/M%C3%B3dulo/Guia%20a%C3%A7%C3%A3o.md';
  const cases = [
    ['', '', ''], ['#', '', ''], ['?raw=1', '', ''],
    ['#titulo', 'titulo', '#titulo'], ['#ação', 'ação', '#ação'],
    ['?raw=1#t%C3%ADtulo', 't%C3%ADtulo', '#t%C3%ADtulo'],
    ['Guia%20a%C3%A7%C3%A3o.md#parte#sub', 'parte#sub', '#parte#sub'],
  ];
  for (const [href, fragment, suffix] of cases) {
    assert.deepEqual(resolveLink(source, href, [source]), {
      status: 'resolved', target: source, via: 'exact', fragment, url: baseUrl + suffix,
    }, href);
  }
});

test('normalização de caminhos preserva separadores, escapes e proteção contra saída da origem', () => {
  const source = 'Modulo/sub/guia.md';
  const target = 'Modulo/doc.md';
  const files = [source, target];
  const paths = ['../doc.md', '..%2Fdoc.md', String.raw`..\doc.md`,
    String.raw`\Modulo\doc.md`, '/Modulo/sub/../doc.md'];
  for (const href of paths) {
    assert.deepEqual(resolveLink(source, href, files), {
      status: 'resolved', target, via: 'exact', fragment: '', url: 'content/Modulo/doc.md',
    }, href);
  }
  for (const href of ['../../../fora.md', '/Modulo/../../fora.md', '%2F..%2Ffora.md']) {
    assert.deepEqual(resolveLink(source, href, files), { status: 'broken', reason: 'outside-source' }, href);
  }
  assert.deepEqual(resolveLink(source, '%ZZ.md', files), { status: 'broken', reason: 'invalid-encoding' });
});

test('links Markdown, imagens, referências, HTML e parênteses; ignora código', () => {
  const text = '[doc](guia.md#titulo)\n![img](imagem(1).png)\n[espaço](<pasta com espaço/doc.md> "Título")\n[ref][id]\n[id]: destino.md\n<a href="outro.md">Outro</a>\n`[ignorar](inline.md)`\n```md\n[x](bloco.md)\n```\n<!-- [x](comentario.md) -->';
  const links = extractLinks(text);
  assert.deepEqual(new Set(links.map((link) => link.href)), new Set(['guia.md#titulo', 'imagem(1).png', 'pasta com espaço/doc.md', 'destino.md', 'outro.md']));
  assert.equal(links.find((link) => link.href === 'guia.md#titulo')!.line, 1);
});

test('links inline preservam escapes, aninhamento, títulos e entradas incompletas', () => {
  const cases: [string, unknown][] = [
    ['[x](file(one(two)).md "title")', [{ href: 'file(one(two)).md', line: 1 }]],
    [String.raw`[x](file\(one\)\ name.md)`, [{ href: 'file(one) name.md', line: 1 }]],
    ['[x](<folder/doc name.md> "title")', [{ href: 'folder/doc name.md', line: 1 }]],
    ['[x](file.md\t"title")', [{ href: 'file.md', line: 1 }]],
    ['[x](unterminated.md', [{ href: 'unterminated.md', line: 1 }]],
    ['[x](file.md\\', [{ href: 'file.md\\', line: 1 }]],
    ['[x](<missing.md)', []], ['[x]()', []], ['[x](<> "title")', []],
    ['[missing][unknown]', []],
  ];
  for (const [source, expected] of cases) assert.deepEqual(extractLinks(source), expected, source);
});

test('links escapados consomem cada par sem encerrar ou duplicar o destino', () => {
  const cases = [
    [String.raw`[x](file\(one\)\ name.md)`, 'file(one) name.md'],
    [String.raw`[x](file\[draft\].md)`, 'file[draft].md'],
    [String.raw`[x](folder\\file.md)`, String.raw`folder\\file.md`],
    [String.raw`[x](file\\).md)`, String.raw`file\\`],
    ['[x](file\\\tname.md)', 'file\\\tname.md'],
    [String.raw`[x](file\)`, 'file)'],
    ['[x](file.md\\', 'file.md\\'],
  ];
  for (const [source, href] of cases) assert.deepEqual(extractLinks(source), [{ href, line: 1 }], source);
});

test('links preservam ordem, linhas e normalização das referências', () => {
  const references = '[x][  KEY   NAME ]\n[KEY name]: <folder/doc.md>\n![KEY name][]\n[KEY name]';
  assert.deepEqual(extractLinks(references), [
    { href: 'folder/doc.md', line: 2 }, { href: 'folder/doc.md', line: 1 },
    { href: 'folder/doc.md', line: 2 }, { href: 'folder/doc.md', line: 3 },
    { href: 'folder/doc.md', line: 4 },
  ]);
  const mixed = '[inline](first.md)\n[ref][id]\n[id]: target.md\n<IMG SRC="photo.png">\n<a HREF=\'last.md\'>last</a>';
  assert.deepEqual(extractLinks(mixed), [
    { href: 'target.md', line: 3 }, { href: 'first.md', line: 1 },
    { href: 'target.md', line: 2 }, { href: 'target.md', line: 3 },
    { href: 'photo.png', line: 4 }, { href: 'last.md', line: 5 },
  ]);
});

test('links mantêm numeração após comentários, código inline e blocos cercados', () => {
  const source = '<!-- hidden\n[x](hidden.md)\n-->\n`[x](inline.md)`\n~~~\n[x](fence.md)\n~~~\n[visible](visible.md)';
  assert.deepEqual(extractLinks(source), [{ href: 'visible.md', line: 8 }]);
  assert.deepEqual(extractLinks(source.replaceAll('\n', '\r\n')), [{ href: 'visible.md', line: 8 }]);
});

test('links preservam crases de comprimentos diferentes e seus fechamentos parciais', () => {
  const cases: [string, unknown][] = [
    ['``[x](hidden.md)``\n[x](visible.md)', [{ href: 'visible.md', line: 2 }]],
    ['`[x](hidden.md)`` [x](visible.md)', [{ href: 'visible.md', line: 1 }]],
    ['``[x](visible.md)`', [{ href: 'visible.md', line: 1 }]],
    ['```[x](hidden.md)``\n[x](visible.md)', [{ href: 'visible.md', line: 2 }]],
    ['prefix ````[x](hidden.md)```', []],
    ['prefix ````[x](visible.md)``', [{ href: 'visible.md', line: 1 }]],
    ['`unclosed\n[x](visible.md)', [{ href: 'visible.md', line: 2 }]],
  ];
  for (const [source, expected] of cases) assert.deepEqual(extractLinks(source), expected, source);
});

test('links preservam referências angulares incompletas e colchetes nos rótulos', () => {
  assert.deepEqual(extractLinks('[a[b]: target.md\n[a[b]'), [
    { href: 'target.md', line: 1 }, { href: 'target.md', line: 1 }, { href: 'target.md', line: 2 },
  ]);
  assert.deepEqual(extractLinks('[id]: <missing.md\n[x][id]'), [
    { href: '<missing.md', line: 1 }, { href: '<missing.md', line: 1 }, { href: '<missing.md', line: 2 },
  ]);
  assert.deepEqual(extractLinks('[x]( \n target.md)'), [{ href: 'target.md', line: 1 }]);
});

test('documentos adversariais longos não provocam backtracking superlinear', () => {
  const size = 100_000;
  for (const prefix of ['<!--', '<', '[']) {
    const text = prefix.repeat(size);
    assert.deepEqual(extractLinks(text), []);
    assert.equal(typeof slugHeading(text), 'string');
  }
  assert.deepEqual(extractHeadings(`# ${' '.repeat(size)}Título ${'#'.repeat(size)}`), [
    { id: 'titulo', text: 'Título', level: 1 },
  ]);
  assert.deepEqual(extractHeadings(`# ${' '.repeat(size)}`), [
    { id: 'section', text: '', level: 1 },
  ]);
  assert.deepEqual(extractLinks(`prefix ${'`'.repeat(size)}\n[x](visible.md)`), [
    { href: 'visible.md', line: 2 },
  ]);
  assert.deepEqual(extractLinks('[incomplete\n'.repeat(10_000)), []);
  assert.deepEqual(extractLinks(`${'[incomplete\n'.repeat(10_000)}] not a definition`), []);
  assert.deepEqual(extractLinks(`${'[incomplete\n'.repeat(10_000)}]:${' '.repeat(size)}`), []);
  const count = 5000;
  const links = extractLinks('[x](target.md)\n'.repeat(count));
  assert.equal(links.length, count);
  assert.deepEqual(links.at(-1), { href: 'target.md', line: count });
}, 5000);

async function fixture() {
  // realpath: no macOS os.tmpdir() fica sob /var, que é symlink para /private/var.
  const root = await realpath(await mkdtemp(path.join(os.tmpdir(), 'wiki-index-')));
  onTestFinished(() => rm(root, { recursive: true, force: true }));
  const sourceDir = path.join(root, 'fontes');
  const publicDir = path.join(root, 'public');
  await mkdir(path.join(sourceDir, 'Módulo Ação', 'CA-GEN'), { recursive: true });
  await mkdir(publicDir);
  return { root, sourceDir, publicDir };
}

test('catálogo vazio mantém contrato e relatório sem links', async () => {
  const { sourceDir, publicDir } = await fixture();
  const { catalog, report } = await buildCatalog({ sourceDir, publicDir });
  assert.deepEqual(catalog, { generatedAt: catalog.generatedAt, documents: [], modules: [], assets: [] });
  assert.deepEqual(report, { generatedAt: catalog.generatedAt, summary: { total: 0, resolved: 0, broken: 0 }, links: [] });
  assert.ok(Number.isFinite(Date.parse(catalog.generatedAt)));
});

test('catálogo ordena módulos e conta apenas documentos sem analisar links TXT ou DDL', async () => {
  const { sourceDir, publicDir } = await fixture();
  for (const name of ['Zeta', 'Alfa']) await mkdir(path.join(sourceDir, name));
  await writeFile(path.join(sourceDir, 'Zeta', 'guia-sem-titulo.MD'), '[ver](../Alfa/nota.TXT)');
  await writeFile(path.join(sourceDir, 'Alfa', 'nota.TXT'), '[não analisar](ausente.md)');
  await writeFile(path.join(sourceDir, 'Alfa', 'esquema.DDL'), '[não analisar](ausente.md)');
  await writeFile(path.join(sourceDir, 'Alfa', 'figura.PNG'), Uint8Array.from([1, 2]));
  const { catalog, report } = await buildCatalog({ sourceDir, publicDir });
  assert.deepEqual(catalog.modules, [{ name: 'Alfa', count: 2 }, { name: 'Zeta', count: 1 }]);
  assert.deepEqual(catalog.documents.map(({ id }) => id), ['Alfa/esquema.DDL', 'Alfa/nota.TXT', 'Zeta/guia-sem-titulo.MD']);
  assert.equal(catalog.documents[2].title, 'guia sem titulo');
  assert.deepEqual(catalog.documents.map(({ headings }) => headings), [[], [], []]);
  assert.deepEqual(catalog.assets, [{ path: 'Alfa/figura.PNG', url: 'content/Alfa/figura.PNG' }]);
  assert.deepEqual(report.summary, { total: 1, resolved: 1, broken: 0 });
  assert.equal((report.links[0] as { target?: string }).target, 'Alfa/nota.TXT');
});

test('integração: catálogo, cópias, acentos, relatório e limpeza só de gerados', async () => {
  const { sourceDir, publicDir } = await fixture();
  const moduleDir = path.join(sourceDir, 'Módulo Ação');
  const original = '# Visão Geral\n## Ação\n## Ação\n[legado](antigo/PROGRAMA.TXT)\n[quebrado](ausente.md)\n[externo](https://example.com)\n![imagem](figura%20a%C3%A7%C3%A3o.png)';
  await writeFile(path.join(moduleDir, 'guia ação.md'), original);
  const legacyBytes = Uint8Array.from([0x41, 0xe7, 0xe3, 0x6f]);
  await writeFile(path.join(moduleDir, 'CA-GEN', 'PROGRAMA.TXT'), legacyBytes);
  await writeFile(path.join(moduleDir, 'esquema.ddl'), 'CREATE TABLE exemplo (id INTEGER);');
  await writeFile(path.join(moduleDir, 'figura ação.png'), Uint8Array.from([1, 2, 3]));
  await writeFile(path.join(moduleDir, 'pacote.zip'), Uint8Array.from([4, 5]));
  await writeFile(path.join(moduleDir, 'ignorar.jsonl'), '{}');
  await writeFile(path.join(publicDir, 'favicon.ico'), 'preservar');
  const { catalog, report } = await buildCatalog({ sourceDir, publicDir });
  assert.equal(catalog.documents.length, 3);
  assert.equal(catalog.assets.length, 2);
  assert.deepEqual(catalog.modules, [{ name: 'Módulo Ação', count: 3 }]);
  assert.deepEqual(catalog.documents.map((item) => item.id), [
    'Módulo Ação/CA-GEN/PROGRAMA.TXT', 'Módulo Ação/esquema.ddl', 'Módulo Ação/guia ação.md',
  ]);
  const doc = catalog.documents.find((item) => item.id === 'Módulo Ação/guia ação.md')!;
  assert.deepEqual(Object.keys(doc).sort(), ['id', 'title', 'module', 'category', 'excerpt', 'searchText', 'assetUrl', 'extension', 'headings', 'modifiedAt'].sort());
  assert.equal(doc.title, 'Visão Geral');
  assert.equal(doc.assetUrl, 'content/M%C3%B3dulo%20A%C3%A7%C3%A3o/guia%20a%C3%A7%C3%A3o.md');
  assert.ok(doc.searchText.includes('visao geral'));
  assert.equal(doc.headings[2].id, 'acao-2');
  assert.ok(Number.isFinite(Date.parse(doc.modifiedAt)));
  assert.ok(Number.isFinite(Date.parse(catalog.generatedAt)));
  assert.equal(catalog.documents.find((item) => item.extension === 'txt')!.searchText, 'acao');
  assert.equal(catalog.documents.find((item) => item.extension === 'txt')!.title, 'PROGRAMA');
  assert.deepEqual(report.summary, { total: 3, resolved: 2, broken: 1 });
  assert.equal(await readFile(path.join(moduleDir, 'guia ação.md'), 'utf8'), original);
  assert.deepEqual(await readFile(path.join(publicDir, 'content', 'Módulo Ação', 'CA-GEN', 'PROGRAMA.TXT')), Buffer.from(legacyBytes));
  assert.deepEqual(JSON.parse(await readFile(path.join(publicDir, 'catalog.json'), 'utf8')), catalog);
  assert.deepEqual(JSON.parse(await readFile(path.join(publicDir, 'link-report.json'), 'utf8')), report);
  const contentDir = path.join(publicDir, 'content', 'Módulo Ação');
  await writeFile(path.join(contentDir, 'manual.txt'), 'não gerado');
  await unlink(path.join(moduleDir, 'esquema.ddl'));
  await unlink(path.join(moduleDir, 'pacote.zip'));
  const second = await buildCatalog({ sourceDir, publicDir });
  assert.equal(second.catalog.documents.length, 2);
  assert.equal(second.catalog.assets.length, 1);
  assert.equal((await readdir(contentDir)).includes('esquema.ddl'), false);
  assert.equal((await readdir(contentDir)).includes('pacote.zip'), false);
  assert.equal(await readFile(path.join(contentDir, 'manual.txt'), 'utf8'), 'não gerado');
  assert.equal(await readFile(path.join(publicDir, 'favicon.ico'), 'utf8'), 'preservar');
});

test('valida todas as saídas antes de copiar ou excluir qualquer arquivo', async () => {
  const { sourceDir, publicDir } = await fixture();
  await writeFile(path.join(sourceDir, 'a.md'), '# Anterior');
  await buildCatalog({ sourceDir, publicDir });
  const catalogBefore = await readFile(path.join(publicDir, 'catalog.json'), 'utf8');
  const reportBefore = await readFile(path.join(publicDir, 'link-report.json'), 'utf8');
  await unlink(path.join(sourceDir, 'a.md'));
  await writeFile(path.join(sourceDir, 'b.md'), '# Novo');
  await writeFile(path.join(sourceDir, 'z.md'), '# Conflito');
  await writeFile(path.join(publicDir, 'content', 'z.md'), 'manual');
  await assert.rejects(buildCatalog({ sourceDir, publicDir }), /untracked output/);
  assert.equal(await readFile(path.join(publicDir, 'content', 'a.md'), 'utf8'), '# Anterior');
  await assert.rejects(readFile(path.join(publicDir, 'content', 'b.md')), { code: 'ENOENT' });
  assert.equal(await readFile(path.join(publicDir, 'content', 'z.md'), 'utf8'), 'manual');
  assert.equal(await readFile(path.join(publicDir, 'catalog.json'), 'utf8'), catalogBefore);
  assert.equal(await readFile(path.join(publicDir, 'link-report.json'), 'utf8'), reportBefore);
});

test('recusa sobrescrever conteúdo não gerado e diretórios sobrepostos', async () => {
  const { sourceDir, publicDir } = await fixture();
  await writeFile(path.join(sourceDir, 'arquivo.md'), '# Novo');
  await mkdir(path.join(publicDir, 'content'));
  await writeFile(path.join(publicDir, 'content', 'arquivo.md'), 'manual');
  await assert.rejects(buildCatalog({ sourceDir, publicDir }), /untracked output/);
  assert.equal(await readFile(path.join(publicDir, 'content', 'arquivo.md'), 'utf8'), 'manual');
  await assert.rejects(buildCatalog({ sourceDir, publicDir: path.join(sourceDir, 'public') }), /overlap/);
});

test('recusa symlink de saída sem modificar seu destino', async () => {
  const { sourceDir, publicDir, root } = await fixture();
  const outside = path.join(root, 'fora');
  await mkdir(outside);
  await writeFile(path.join(sourceDir, 'arquivo.md'), '# Novo');
  await symlink(outside, path.join(publicDir, 'content'), process.platform === 'win32' ? 'junction' : 'dir');
  await assert.rejects(buildCatalog({ sourceDir, publicDir }), /symlink/);
  assert.deepEqual(await readdir(outside), []);
});

// O template não traz wiki.config.json: ele só existe no projeto gerado pela skill.
const projectConfigPath = fileURLToPath(new URL('../wiki.config.json', import.meta.url));

test.skipIf(!existsSync(projectConfigPath))('lê aplicações e camadas do wiki.config.json do projeto', async () => {
  const config = parseWikiConfig(await readFile(projectConfigPath, 'utf8'));
  assert.ok(config.applications.length > 0);
  assert.equal(config.applications[0].base, '');
  assert.ok(config.layers.length > 0);
});

test('rejeita wiki.config.json inconsistente ou com caminhos', () => {
  const layers = [{ id: 'legado', label: 'Sistema legado' }];
  const app = (id: string, source: string, base: string) => ({ id, label: id.toUpperCase(), source, base });
  const parse = (value: unknown) => () => parseWikiConfig(`\uFEFF${JSON.stringify(value)}`);
  assert.deepEqual(parseWikiConfig(JSON.stringify({ applications: [app('alfa', '_alfa_sdd', ''), app('beta', '_beta_sdd', 'beta/')], layers })).layers, layers);
  assert.throws(parse({ applications: [], layers }), /ao menos uma/);
  assert.throws(parse({ applications: [app('alfa', '_alfa_sdd', '')] }), /ao menos uma/);
  assert.throws(parse({ applications: [app('alfa', '_a', ''), app('alfa', '_b', 'alfa/')], layers }), /duplicados/);
  assert.throws(parse({ applications: [app('alfa', '_alfa_sdd', 'alfa/')], layers }), /base/);
  assert.throws(parse({ applications: [app('alfa', '_alfa_sdd', ''), app('beta', '_beta_sdd', '')], layers }), /base/);
  assert.throws(parse({ applications: [app('alfa', '../fora', '')], layers }), /nomes simples/);
  assert.throws(parse({ applications: [app('alfa', '..', '')], layers }), /nomes simples/);
  assert.throws(parse({ applications: [app('alfa', '_alfa_sdd', '')], layers: [{ id: 'a/b', label: 'X' }] }), /nomes simples/);
});