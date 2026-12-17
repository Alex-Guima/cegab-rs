#!/usr/bin/env node
// Cria um portal "wiki frontend" (Angular 19 + Vitest) a partir do template da skill
// solucao-cria-wiki-frontend. Equivalente multiplataforma (Windows, macOS, Linux) de
// new-wiki-frontend.ps1: mesmos parâmetros, mesmas validações, mesma saída.
//
// Cria a pasta --destination (caminho completo do projeto) a partir de template/, substitui
// os tokens __PROJECT_NAME__, __PORTAL_TITLE__ e __DEV_PORT__ e gera wiki.config.json com
// aplicações, camadas e rótulos do menu. NÃO cria nem copia pastas de documentação
// (_<id>_sdd): elas são incluídas depois pelo usuário. Aborta, sem gravar nada, se algum
// arquivo do template já existir no destino.
//
// Exemplo (macOS/Linux):
//   node new-wiki-frontend.mjs --wiki-name XPTO-wiki-frontend --system-name XPTO \
//     --destination ~/dev/XPTO-wiki-frontend --portal-title XPTO --organization ORG \
//     --menu-group Clientes --menu-subgroup Cadastro \
//     --application XPTO --application "XPTO Mobile=_xpto_mobile_sdd" --port 4202
import { chmodSync, existsSync, mkdirSync, readdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';

const USAGE = `Uso: new-wiki-frontend.mjs --wiki-name <nome> --system-name <sistema> --destination <pasta>
  --portal-title <titulo> --organization <org> --menu-group <grupo> --menu-subgroup <subgrupo>
  [--package-name <pacote>] [--application <ROTULO|ROTULO=pasta>]... [--layer <id=Rotulo>]...
  [--subtitle <texto>] [--brand-mark <letra>] [--port <1024-65535>]

  --package-name   padrão: --wiki-name em minúsculas
  --application    repetível, na ordem do menu; padrão: --system-name
  --layer          repetível; padrão: legado=Sistema legado, frontend=Frontend, backend=Backend`;

function fail(message) {
  console.error(`Erro: ${message}`);
  process.exit(1);
}

let values;
try {
  ({ values } = parseArgs({
    options: {
      'wiki-name': { type: 'string' },
      'system-name': { type: 'string' },
      destination: { type: 'string' },
      'package-name': { type: 'string' },
      'portal-title': { type: 'string' },
      application: { type: 'string', multiple: true },
      organization: { type: 'string' },
      subtitle: { type: 'string', default: 'Base de Conhecimento' },
      'brand-mark': { type: 'string' },
      'menu-group': { type: 'string' },
      'menu-subgroup': { type: 'string' },
      layer: { type: 'string', multiple: true },
      port: { type: 'string', default: '4201' },
      help: { type: 'boolean', short: 'h' },
    },
    strict: true,
  }));
} catch (error) {
  fail(`${error.message}\n\n${USAGE}`);
}
if (values.help) {
  console.log(USAGE);
  process.exit(0);
}

const required = ['wiki-name', 'system-name', 'destination', 'portal-title', 'organization', 'menu-group', 'menu-subgroup'];
const missing = required.filter((name) => !values[name] || !values[name].trim());
if (missing.length) fail(`parâmetro(s) obrigatório(s) ausente(s): ${missing.map((m) => `--${m}`).join(', ')}\n\n${USAGE}`);

const template = path.join(path.dirname(path.dirname(fileURLToPath(import.meta.url))), 'template');
if (!existsSync(template) || !statSync(template).isDirectory()) fail(`Template nao encontrado: ${template}`);

const slug = (value) => value.normalize('NFD').replace(/\p{Mn}/gu, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '');

const wikiName = values['wiki-name'].trim();
if (!/^[A-Za-z0-9][A-Za-z0-9-]*$/.test(wikiName)) fail(`WikiName invalido: '${wikiName}' (use letras sem acento, numeros e hifen; ex.: XPTO-wiki-frontend).`);
const projectName = (values['package-name'] ?? wikiName.toLowerCase()).trim();
if (!/^[a-z0-9][a-z0-9._-]*$/.test(projectName)) fail(`PackageName invalido: '${projectName}' (use minusculas, numeros, ponto, hifen).`);

const portalTitle = values['portal-title'].trim();
const port = Number(values.port);
if (!Number.isInteger(port) || port < 1024 || port > 65535) fail(`Port invalida: '${values.port}' (use um inteiro entre 1024 e 65535).`);

// "~" não é expandido quando o caminho vem entre aspas; trata aqui para macOS/Linux.
const rawDestination = values.destination.trim();
const destination = path.resolve(rawDestination === '~' ? homedir() : rawDestination.replace(/^~(?=[\\/])/, homedir()));
const brandMark = values['brand-mark'] || portalTitle.charAt(0).toUpperCase();

const layerInput = values.layer?.length ? values.layer : ['legado=Sistema legado', 'frontend=Frontend', 'backend=Backend'];
const layerItems = layerInput.map((item) => {
  const index = item.indexOf('=');
  const id = (index < 0 ? item : item.slice(0, index)).trim();
  const label = index < 0 ? '' : item.slice(index + 1).trim();
  if (!/^[a-z0-9][a-z0-9-]*$/.test(id) || !label) fail(`Camada invalida: '${item}' (formato id=Rotulo).`);
  return { id, label };
});

const appInput = values.application?.length ? values.application : [values['system-name'].trim()];
const apps = [];
for (const item of appInput) {
  const index = item.indexOf('=');
  const label = (index < 0 ? item : item.slice(0, index)).trim();
  const id = slug(label);
  if (!id) fail(`Aplicacao invalida: '${item}'.`);
  const folder = index < 0 ? '' : item.slice(index + 1).trim();
  const source = folder || `_${id.replace(/-/g, '_')}_sdd`;
  if (!/^[\w.-]+$/.test(source) || source === '..' || source === '.') fail(`Pasta de documentacao invalida para '${label}': '${source}' (use nome simples, sem caminho).`);
  apps.push({ id, label, source, base: apps.length === 0 ? '' : `${id}/` });
}
const duplicated = [...new Set(apps.map((a) => a.id).filter((id, i, all) => all.indexOf(id) !== i))];
if (duplicated.length) fail(`Ids de aplicacao duplicados: ${duplicated.join(', ')}`);
const layerIds = layerItems.map((l) => l.id);
const reserved = apps.filter((a) => a.base && layerIds.includes(a.id));
if (reserved.length) fail(`Id de aplicacao conflita com id de camada: ${reserved.map((a) => a.id).join(', ')}`);

// Artefatos locais do template (testes/instalação na fonte) nunca vão para a wiki gerada.
const SKIP_DIRS = new Set(['node_modules', 'coverage', 'reports', 'dist', '.angular']);
const SKIP_FILES = new Set(['.npmignore', '.gitignore', '.DS_Store']);
// O npm descarta arquivos .gitignore ao publicar; por isso o template o traz como "gitignore".
const targetRelative = (relative) => (relative === 'gitignore' ? '.gitignore' : relative);

function listFiles(dir, prefix = '') {
  const out = [];
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    const relative = prefix ? path.join(prefix, entry.name) : entry.name;
    if (entry.isDirectory()) {
      if (!prefix && SKIP_DIRS.has(entry.name)) continue;
      out.push(...listFiles(path.join(dir, entry.name), relative));
    } else if (entry.isFile()) {
      if ((!prefix && SKIP_FILES.has(entry.name)) || entry.name === '.DS_Store') continue;
      out.push(relative);
    }
  }
  return out;
}

const files = listFiles(template);
const collisions = files.map((f) => path.join(destination, targetRelative(f))).filter((p) => existsSync(p));
if (existsSync(path.join(destination, 'wiki.config.json'))) collisions.push(path.join(destination, 'wiki.config.json'));
if (collisions.length) fail(`Destino ja contem arquivos do template; nada foi gravado:\n  ${collisions.join('\n  ')}`);

const tokens = { __PROJECT_NAME__: projectName, __PORTAL_TITLE__: portalTitle, __DEV_PORT__: String(port) };
const BINARY = new Set(['.ico', '.png', '.jpg', '.jpeg', '.gif', '.webp', '.woff', '.woff2']);
for (const relative of files) {
  const source = path.join(template, relative);
  const target = path.join(destination, targetRelative(relative));
  mkdirSync(path.dirname(target), { recursive: true });
  if (BINARY.has(path.extname(relative).toLowerCase())) {
    writeFileSync(target, readFileSync(source));
  } else {
    let text = readFileSync(source, 'utf8');
    for (const [key, value] of Object.entries(tokens)) text = text.split(key).join(value);
    writeFileSync(target, text, 'utf8');
  }
  // Preserva o bit de execução (ex.: .s2i/bin/assemble e run) no macOS/Linux.
  chmodSync(target, statSync(source).mode & 0o777);
}

const json = (value) => JSON.stringify(value);
const appJson = apps.map((a) => `    { "id": ${json(a.id)}, "label": ${json(a.label)}, "source": ${json(a.source)}, "base": ${json(a.base)} }`).join(',\n');
const layerJson = layerItems.map((l) => `    { "id": ${json(l.id)}, "label": ${json(l.label)} }`).join(',\n');
const config = `{
  "portalTitle": ${json(portalTitle)},
  "organization": ${json(values.organization)},
  "subtitle": ${json(values.subtitle)},
  "brandMark": ${json(brandMark)},
  "menu": { "group": ${json(values['menu-group'])}, "subgroup": ${json(values['menu-subgroup'])} },
  "applications": [
${appJson}
  ],
  "layers": [
${layerJson}
  ]
}
`;
writeFileSync(path.join(destination, 'wiki.config.json'), config, 'utf8');

console.log(`Portal criado em ${destination} (${files.length + 1} arquivos).`);
console.log(`Projeto: ${projectName} | Porta: ${port}`);
for (const a of apps) console.log(`  ${a.label} -> ${a.source}/{${layerIds.join(',')}} -> public/${a.base}<camada>`);
