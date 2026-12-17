import { copyFile, lstat, mkdir, readFile, readdir, stat, unlink, writeFile } from 'node:fs/promises';
import type { Stats } from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

export interface Heading {
  id: string;
  text: string;
  level: number;
}

export interface ExtractedLink {
  href: string;
  line: number;
}

export type LinkResolution =
  | { status: 'external' }
  | { status: 'broken'; reason: string }
  | { status: 'resolved'; target: string; via: string; fragment: string; url: string };

export interface CatalogDocument {
  id: string;
  title: string;
  module: string;
  category: string;
  excerpt: string;
  searchText: string;
  assetUrl: string;
  extension: string;
  headings: Heading[];
  modifiedAt: string;
}

export interface CatalogAsset {
  path: string;
  url: string;
}

export type ReportLink = { source: string } & ExtractedLink & LinkResolution;

export interface Catalog {
  generatedAt: string;
  documents: CatalogDocument[];
  modules: { name: string; count: number }[];
  assets: CatalogAsset[];
}

export interface LinkReport {
  generatedAt: string;
  summary: { total: number; resolved: number; broken: number };
  links: ReportLink[];
}

interface Fence {
  char: string;
  length: number;
}

type AddLink = (href: string, offset: number) => void;

const projectDir = fileURLToPath(new URL('../', import.meta.url));
const documentExtensions = new Set(['.md', '.txt', '.ddl']);
const assetExtensions = new Set(['.png', '.jpg', '.jpeg', '.gif', '.webp', '.svg', '.pdf', '.zip']);
const supported = (name: string): boolean => documentExtensions.has(path.posix.extname(name).toLowerCase())
  || assetExtensions.has(path.posix.extname(name).toLowerCase());
const compare = (a: string, b: string): number => {
  if (a < b) return -1;
  if (a > b) return 1;
  return 0;
};
const safeRelative = (name: unknown): name is string => typeof name === 'string' && name !== ''
  && !name.includes('\\') && !name.includes('\0') && !name.startsWith('/')
  && !/^[a-z]:/i.test(name) && name.split('/').every((part) => part && part !== '.' && part !== '..');
const contentUrl = (name: string): string => `content/${name.split('/').map(encodeURIComponent).join('/')}`;
const errorCode = (error: unknown): string | undefined => (error as NodeJS.ErrnoException | undefined)?.code;

export function normalizeText(text: string): string {
  return text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();
}

// WHATWG windows-1252 mapping for 0x80-0x9F. Decoded manually because some Node 22
// releases (e.g. 22.13.1) decode 'windows-1252' in TextDecoder as plain latin1.
const windows1252High = [
  0x20ac, 0x81, 0x201a, 0x192, 0x201e, 0x2026, 0x2020, 0x2021, 0x2c6, 0x2030, 0x160, 0x2039, 0x152, 0x8d, 0x17d, 0x8f,
  0x90, 0x2018, 0x2019, 0x201c, 0x201d, 0x2022, 0x2013, 0x2014, 0x2dc, 0x2122, 0x161, 0x203a, 0x153, 0x9d, 0x17e, 0x178,
];

function decodeWindows1252(bytes: Uint8Array): string {
  let text = '';
  for (const byte of bytes) {
    text += String.fromCharCode(byte >= 0x80 && byte <= 0x9f ? windows1252High[byte - 0x80] : byte);
  }
  return text;
}

// IBM-1047 (EBCDIC Latin-1) to Unicode. Mainframe exports (e.g. CA GEN sources)
// arrive as fixed 80-column records without line breaks.
const ibm1047 = ('000102039C09867F978D8E0B0C0D0E0F101112139D0A08871819928F1C1D1E1F'
  + '808182838485171B88898A8B8C050607909116939495960498999A9B14159E1A20A0E2E4E0E1E3E5E7F1A22E3C282B7C'
  + '26E9EAEBE8EDEEEFECDF21242A293B5E2D2FC2C4C0C1C3C5C7D1A62C255F3E3FF8C9CACBC8CDCECFCC603A2340273D22'
  + 'D8616263646566676869ABBBF0FDFEB1B06A6B6C6D6E6F707172AABAE6B8C6A4B57E737475767778797AA1BFD05BDEAE'
  + 'ACA3A5B7A9A7B6BCBDBEDDA8AF5DB4D77B414243444546474849ADF4F6F2F3F57D4A4B4C4D4E4F505152B9FBFCF9FAFF'
  + '5CF7535455565758595AB2D4D6D2D3D530313233343536373839B3DBDCD9DA9F').match(/../g)!
  .map((pair) => Number.parseInt(pair, 16));
const ebcdicRecordLength = 80;

function looksLikeEbcdic(bytes: Uint8Array): boolean {
  if (!bytes.length || bytes.length % ebcdicRecordLength) return false;
  let spaces = 0;
  for (const byte of bytes) {
    if (byte === 0x0a || byte === 0x0d) return false;
    if (byte === 0x40) spaces++;
  }
  return spaces / bytes.length >= 0.2;
}

function decodeEbcdic(bytes: Uint8Array): string {
  const lines: string[] = [];
  for (let start = 0; start < bytes.length; start += ebcdicRecordLength) {
    const record = bytes.subarray(start, start + ebcdicRecordLength);
    lines.push(Array.from(record, (byte) => String.fromCharCode(ibm1047[byte])).join('').trimEnd());
  }
  return lines.join('\n');
}

export function decodeText(bytes: Uint8Array): string {
  try {
    return new TextDecoder('utf-8', { fatal: true }).decode(bytes);
  } catch (error) {
    if (!(error instanceof TypeError)) throw error;
    return looksLikeEbcdic(bytes) ? decodeEbcdic(bytes) : decodeWindows1252(bytes);
  }
}

// Stop after the first missing closing delimiter: retrying at every opening
// delimiter would repeatedly scan the same suffix of malformed documents.
function replaceDelimited(text: string, opening: string, closing: string, replacement: (value: string) => string): string {
  const parts: string[] = [];
  let cursor = 0;
  while (cursor < text.length) {
    const start = text.indexOf(opening, cursor);
    if (start < 0) break;
    const end = text.indexOf(closing, start + opening.length);
    if (end < 0) break;
    const next = end + closing.length;
    parts.push(text.slice(cursor, start), replacement(text.slice(start, next)));
    cursor = next;
  }
  parts.push(text.slice(cursor));
  return parts.join('');
}

function replaceMarkdownLabels(text: string): string {
  const parts: string[] = [];
  let cursor = 0;
  let search = 0;
  while (search < text.length) {
    const start = text.indexOf('[', search);
    if (start < 0) break;
    const labelEnd = text.indexOf(']', start + 1);
    if (labelEnd < 0) break;
    search = labelEnd + 1;
    if (text[search] !== '(') continue;
    const end = text.indexOf(')', search + 1);
    if (end < 0) break;
    const prefixEnd = start > cursor && text[start - 1] === '!' ? start - 1 : start;
    parts.push(text.slice(cursor, prefixEnd), text.slice(start + 1, labelEnd));
    cursor = end + 1;
    search = cursor;
  }
  parts.push(text.slice(cursor));
  return parts.join('');
}

function plainText(text: string): string {
  const uncommented = replaceDelimited(text, '<!--', '-->', () => ' ');
  const untagged = replaceDelimited(uncommented, '<', '>', () => ' ');
  return replaceMarkdownLabels(untagged).replace(/[`*_~#>|]/g, ' ').replace(/\s+/g, ' ').trim();
}

export function slugHeading(text: string, used: Map<string, boolean> = new Map()): string {
  const normalized = normalizeText(plainText(text)).replace(/[^\p{L}\p{N}]+/gu, '-');
  const start = normalized.startsWith('-') ? 1 : 0;
  const end = normalized.endsWith('-') ? normalized.length - 1 : normalized.length;
  const base = normalized.slice(start, end) || 'section';
  let slug = base;
  let suffix = 2;
  while (used.has(slug)) slug = `${base}-${suffix++}`;
  used.set(slug, true);
  return slug;
}

function readOpeningFence(line: string): Fence | undefined {
  const match = /^ {0,3}(`{3,}|~{3,})/.exec(line);
  if (!match) return undefined;
  const info = line.slice(match[0].length);
  if (/[\r\u2028\u2029]/.test(info) || (match[1][0] === '`' && info.includes('`'))) return undefined;
  return { char: match[1][0], length: match[1].length };
}

// Blank fenced blocks without changing line numbers. Closing fences must use
// the opening character and at least the opening fence's length.
function withoutFences(text: string): string {
  let fence: Fence | undefined;
  return text.split(/\r?\n/).map((line) => {
    if (fence) {
      if (new RegExp(`^ {0,3}${fence.char}{${fence.length},}\\s*$`).test(line)) fence = undefined;
      return '';
    }
    const opening = readOpeningFence(line);
    if (opening) {
      fence = opening;
      return '';
    }
    return line;
  }).join('\n');
}

function readAtxHeading(line: string): { title: string; level: number } | undefined {
  const start = /^ {0,3}(#{1,6})(?=\s|$)/.exec(line);
  if (!start) return undefined;
  const content = line.slice(start[0].length).trim();
  if (/[\r\u2028\u2029]/.test(content)) return undefined;
  let end = content.length;
  while (end > 0 && content[end - 1] === '#') end--;
  // Closing hashes require whitespace before them, not just the opening fence.
  const title = end > 0 && end < content.length && /\s/.test(content[end - 1])
    ? content.slice(0, end).trimEnd() : content;
  return { title, level: start[1].length };
}

export function extractHeadings(text: string): Heading[] {
  const lines = withoutFences(text).split('\n');
  const used = new Map<string, boolean>();
  const headings: Heading[] = [];
  let skipUnderline = false;
  for (const [index, line] of lines.entries()) {
    if (skipUnderline) {
      skipUnderline = false;
      continue;
    }
    const atx = readAtxHeading(line);
    let title: string;
    let level: number;
    if (atx) {
      title = atx.title;
      level = atx.level;
    } else if (line.trim() && !/^\s{4}/.test(line)
      && /^ {0,3}(=+|-+)\s*$/.test(lines[index + 1] || '')) {
      title = line.trim();
      level = lines[index + 1].trim()[0] === '=' ? 1 : 2;
      skipUnderline = true;
    } else continue;
    title = plainText(title);
    headings.push({ id: slugHeading(title, used), text: title, level });
  }
  return headings;
}

export function categorizeDocument(relativePath: string): string {
  const name = normalizeText(relativePath).replace(/[_-]+/g, ' ');
  const rules: [string, RegExp][] = [
    ['Decisões', /decis|decision|\badr\b/],
    ['Rastreabilidade', /rastreab|traceab/],
    ['Legado', /ca[ /-]?gen|legacy|legado|\bcobol\b/],
    ['Arquitetura', /arquitet|architect|\bc4\b|containers?|component[es]*|context[oa]?|dependencies|dependencias|deployment|implantacao|\bdesign\b/],
    ['Requisitos', /requisit|requirement|permissions|permissoes|\bdomain\b|dominio/],
    ['Requisitos', /historias?[ /]?(?:de[ /]?)?usuario|user[ /]?stor/],
    ['Fluxos', /fluxo|\bflows?\b|workflow|state[ /]?machine/],
    ['Fluxos', /maquinas?[ /]?(?:de[ /]?)?estados?/],
    ['Dados', /\bdatabase\b|\bdados\b|data[ /]?(?:dictionary|model)|dicionario|\berd\b|entidade|relationship|procedures|(?:\.ddl$)/],
    ['Implementação', /implement|\btasks?\b|tarefas|planejamento|code[ /]?analysis|analise[ /]?(?:de[ /]?)?codigo/],
    ['Revisão', /revis|review|gaps|lacunas|questions|duvidas|confidence|confianca|edge[ /]?cases|limite[ /]?casos|resolver[ /]?depois/],
  ];
  const category = rules.find(([, expression]) => expression.test(name))?.[0];
  return category || 'Documentação';
}

function linkReferenceKey(value: string): string {
  return value.trim().replace(/\s+/g, ' ').toLowerCase();
}

function readDefinitionDestination(clean: string, labelEnd: number, angleEnd: number):
  { href: string; next: number; angleEnd: number } | undefined {
  const destination = /^\s*(\S+)/.exec(clean.slice(labelEnd + 2));
  if (!destination) return undefined;
  const start = labelEnd + 2 + destination[0].length - destination[1].length;
  if (angleEnd >= 0 && angleEnd < start + 1) angleEnd = clean.indexOf('>', start + 1);
  const enclosed = clean[start] === '<' && angleEnd > start + 1;
  const href = enclosed ? clean.slice(start + 1, angleEnd) : destination[1];
  return { href, next: enclosed ? angleEnd + 1 : start + href.length, angleEnd };
}

function collectLinkDefinitions(clean: string, add: AddLink): Map<string, string> {
  const definitions = new Map<string, string>();
  let cursor = 0;
  let labelEnd = -1;
  let angleEnd = clean.indexOf('>');
  for (const match of clean.matchAll(/^ {0,3}\[/gm)) {
    if (match.index < cursor) continue;
    const labelStart = match.index + match[0].length;
    if (labelEnd < labelStart) labelEnd = clean.indexOf(']', labelStart);
    if (labelEnd < 0) break;
    if (labelEnd === labelStart || clean[labelEnd + 1] !== ':') continue;
    const destination = readDefinitionDestination(clean, labelEnd, angleEnd);
    // No non-whitespace remains, so no later candidate can have a destination.
    if (!destination) break;
    cursor = destination.next;
    angleEnd = destination.angleEnd;
    definitions.set(linkReferenceKey(clean.slice(labelStart, labelEnd)), destination.href);
    add(destination.href, match.index);
  }
  return definitions;
}

function readBareLinkDestination(clean: string, start: number): string {
  let href = '';
  let depth = 0;
  let skipEscapedCharacter = false;
  for (let cursor = start; cursor < clean.length; cursor++) {
    if (skipEscapedCharacter) {
      skipEscapedCharacter = false;
      continue;
    }
    const char = clean[cursor];
    if (char === '\\' && cursor + 1 < clean.length) {
      href += char + clean[cursor + 1];
      skipEscapedCharacter = true;
      continue;
    }
    if ((char === ')' && depth === 0) || /\s/.test(char)) break;
    if (char === '(') depth++;
    if (char === ')') depth--;
    href += char;
  }
  return href;
}

function readInlineLinkDestination(clean: string, start: number): string {
  if (clean[start] !== '<') return readBareLinkDestination(clean, start);
  const end = clean.indexOf('>', start + 1);
  return end < 0 ? '' : clean.slice(start + 1, end);
}

function collectMarkdownLine(clean: string, line: string, offset: number, cursor: number,
  definitions: Map<string, string>, add: AddLink): number {
  let search = Math.max(0, cursor - offset);
  while (search < line.length) {
    const start = line.indexOf('[', search);
    if (start < 0 || line.indexOf(']', start + 1) < 0) break;
    const imageStart = start > search && line[start - 1] === '!' ? start - 1 : start;
    const absolute = offset + imageStart;
    // Anchoring prevents retries for each '[' in an unterminated label.
    const match = /^!?\[([^\]\n]*)\](?:\((\s*)|\[([^\]\n]*)\])?/.exec(clean.slice(absolute))!;
    const href = match[2] === undefined
      ? definitions.get(linkReferenceKey(match[3] || match[1]))
      : readInlineLinkDestination(clean, absolute + match[0].length);
    if (href) add(href, absolute);
    cursor = absolute + match[0].length;
    search = cursor - offset;
  }
  return cursor;
}

function collectMarkdownLinks(clean: string, definitions: Map<string, string>, add: AddLink): void {
  let offset = 0;
  let cursor = 0;
  for (const line of clean.split('\n')) {
    cursor = collectMarkdownLine(clean, line, offset, cursor, definitions, add);
    offset += line.length + 1;
  }
}

function maskInlineCode(line: string): string {
  const runs = Array.from(line.matchAll(/`+/g), (match) => ({ start: match.index, end: match.index + match[0].length }));
  const suffixMax = new Array<number>(runs.length + 1).fill(0);
  for (let index = runs.length - 1; index >= 0; index--) {
    suffixMax[index] = Math.max(runs[index].end - runs[index].start, suffixMax[index + 1]);
  }
  const parts: string[] = [];
  let cursor = 0;
  let index = 0;
  while (index < runs.length) {
    const start = Math.max(cursor, runs[index].start);
    const length = runs[index].end - start;
    // Preserve the old greedy delimiter/backreference behavior without retries.
    const delimiter = Math.max(Math.floor(length / 2), Math.min(length, suffixMax[index + 1]));
    if (!delimiter) break;
    let next = start + delimiter * 2;
    if (delimiter * 2 > length) {
      do { index++; } while (runs[index].end - runs[index].start < delimiter);
      next = runs[index].start + delimiter;
    }
    parts.push(line.slice(cursor, start), ' '.repeat(next - start));
    cursor = next;
    if (cursor === runs[index].end) index++;
  }
  parts.push(line.slice(cursor));
  return parts.join('');
}

function lineAtOffset(offsets: number[], offset: number): number {
  let lower = 0;
  let upper = offsets.length;
  while (lower < upper) {
    const middle = Math.floor((lower + upper) / 2);
    if (offsets[middle] <= offset) lower = middle + 1;
    else upper = middle;
  }
  return lower;
}

export function extractLinks(text: string): ExtractedLink[] {
  const uncommented = replaceDelimited(withoutFences(text), '<!--', '-->', (value) => value.replace(/[^\n]/g, ' '));
  const clean = uncommented.split('\n').map(maskInlineCode).join('\n');
  const offsets = [0];
  for (let index = 0; index < clean.length; index++) {
    if (clean[index] === '\n') offsets.push(index + 1);
  }
  const links: ExtractedLink[] = [];
  const add: AddLink = (href, offset) => {
    links.push({ href: href.replace(/\\([()\[\] ])/g, '$1'), line: lineAtOffset(offsets, offset) });
  };
  const definitions = collectLinkDefinitions(clean, add);
  collectMarkdownLinks(clean, definitions, add);
  for (const match of clean.matchAll(/\b(?:href|src)\s*=\s*["']([^"']+)["']/gi)) add(match[1], match.index);
  return links;
}

function resolveDocumentPath(sourcePath: string, decodedPath: string): string {
  if (!decodedPath) return sourcePath;
  const targetPath = decodedPath.startsWith('/')
    ? decodedPath.slice(1) : path.posix.join(path.posix.dirname(sourcePath), decodedPath);
  return path.posix.normalize(targetPath);
}

export function resolveLink(sourcePath: string, href: string, paths: Iterable<string>): LinkResolution {
  if (/^(?:[a-z][a-z\d+.-]*:|\/\/)/i.test(href)) return { status: 'external' };
  const hash = href.indexOf('#');
  const fragment = hash >= 0 ? href.slice(hash + 1) : '';
  const pathname = (hash >= 0 ? href.slice(0, hash) : href).split('?')[0];
  let decoded: string;
  try { decoded = decodeURIComponent(pathname).replace(/\\/g, '/'); }
  catch { return { status: 'broken', reason: 'invalid-encoding' }; }
  const requested = resolveDocumentPath(sourcePath, decoded);
  if (!safeRelative(requested)) return { status: 'broken', reason: 'outside-source' };
  const candidates = [...paths];
  const fragmentSuffix = fragment ? `#${fragment}` : '';
  const success = (target: string, via: string): LinkResolution => ({ status: 'resolved', target, via, fragment,
    url: `${contentUrl(target)}${fragmentSuffix}` });
  if (candidates.includes(requested)) return success(requested, 'exact');
  const insensitive = candidates.filter((name) => name.toLowerCase() === requested.toLowerCase());
  if (insensitive.length === 1) return success(insensitive[0], 'case-insensitive');
  if (insensitive.length > 1) return { status: 'broken', reason: 'ambiguous' };
  const alias = (name: string): string => name.replace(/c4-context(?=\.[^.]+$)/i, 'c4-contexto')
    .replace(/c4-components(?=\.[^.]+$)/i, 'c4-componentes')
    .replace(/(^|\/)flowcharts\//gi, '$1fluxogramas/');
  const aliased = alias(requested);
  const aliases = candidates.filter((name) => name.toLowerCase() === aliased.toLowerCase());
  if (aliases.length === 1) return success(aliases[0], 'alias');
  const module = sourcePath.split('/')[0].toLowerCase();
  const basenames = new Set([path.posix.basename(requested).toLowerCase(), path.posix.basename(aliased).toLowerCase()]);
  const moved = candidates.filter((name) => name.split('/')[0].toLowerCase() === module
    && basenames.has(path.posix.basename(name).toLowerCase()));
  if (moved.length === 1) return success(moved[0], 'module-basename');
  const reason = moved.length > 1 ? 'ambiguous' : 'not-found';
  return { status: 'broken', reason };
}

async function walk(directory: string, prefix = ''): Promise<string[]> {
  const files: string[] = [];
  for (const entry of await readdir(directory, { withFileTypes: true })) {
    const name = prefix ? `${prefix}/${entry.name}` : entry.name;
    if (entry.isDirectory()) files.push(...await walk(path.join(directory, entry.name), name));
    else if (entry.isFile() && supported(name)) files.push(name);
  }
  return files.sort(compare);
}

async function optionalStat(name: string): Promise<Stats | undefined> {
  try { return await lstat(name); } catch (error) { if (errorCode(error) !== 'ENOENT') throw error; }
  return undefined;
}

// Never traverse output symlinks, and never recursively delete the content tree.
async function assertOutputPath(name: string): Promise<void> {
  const absolute = path.resolve(name);
  const { root } = path.parse(absolute);
  let current = root;
  for (const segment of absolute.slice(root.length).split(path.sep)) {
    current = path.join(current, segment);
    if ((await optionalStat(current))?.isSymbolicLink()) throw new Error(`Output symlink is not allowed: ${current}`);
  }
}

function overlaps(a: string, b: string): boolean {
  const relative = path.relative(a, b);
  return !relative || (!relative.startsWith(`..${path.sep}`) && relative !== '..' && !path.isAbsolute(relative));
}

async function readOwnedOutput(catalogPath: string): Promise<Set<string>> {
  let previous: Partial<Pick<Catalog, 'documents' | 'assets'>> | undefined;
  try { previous = JSON.parse(await readFile(catalogPath, 'utf8')); }
  catch (error) { if (errorCode(error) !== 'ENOENT') throw error; }
  const names: unknown[] = [...(previous?.documents || []).map((doc) => doc.id), ...(previous?.assets || []).map((asset) => asset.path)];
  return new Set(names.filter((name): name is string => safeRelative(name) && supported(name)));
}

async function validateOutputFiles(publicDir: string, files: string[], owned: Set<string>): Promise<void> {
  // Complete validation before copying or removing anything.
  for (const name of new Set([...files, ...owned])) {
    const destination = path.join(publicDir, 'content', name);
    await assertOutputPath(destination);
    const existing = await optionalStat(destination);
    if (existing && (!existing.isFile() || (!owned.has(name) && files.includes(name)))) {
      throw new Error(`Refusing to overwrite untracked output: ${destination}`);
    }
  }
}

async function readDocument(sourceDir: string, name: string, extension: string):
  Promise<{ document: CatalogDocument; text: string }> {
  const source = path.join(sourceDir, name);
  const text = decodeText(await readFile(source));
  const headings = extension === 'md' ? extractHeadings(text) : [];
  const humanized = path.posix.basename(name, path.posix.extname(name)).replace(/[-_]+/g, ' ').replace(/\s+/g, ' ').trim();
  const document: CatalogDocument = { id: name, title: headings[0]?.text || humanized, module: name.split('/')[0],
    category: categorizeDocument(name), excerpt: plainText(text).slice(0, 240),
    searchText: normalizeText(plainText(text)), assetUrl: contentUrl(name), extension, headings,
    modifiedAt: (await stat(source)).mtime.toISOString() };
  return { document, text };
}

function collectDocumentLinks(name: string, text: string, files: string[]): ReportLink[] {
  const links: ReportLink[] = [];
  for (const link of extractLinks(text)) {
    const result = resolveLink(name, link.href, files);
    if (result.status !== 'external') links.push({ source: name, ...link, ...result });
  }
  return links;
}

async function indexFiles(sourceDir: string, files: string[]):
  Promise<{ documents: CatalogDocument[]; assets: CatalogAsset[]; links: ReportLink[] }> {
  const documents: CatalogDocument[] = [];
  const assets: CatalogAsset[] = [];
  const links: ReportLink[] = [];
  for (const name of files) {
    const extension = path.posix.extname(name).slice(1).toLowerCase();
    if (!documentExtensions.has(`.${extension}`)) {
      assets.push({ path: name, url: contentUrl(name) });
      continue;
    }
    const { document, text } = await readDocument(sourceDir, name, extension);
    documents.push(document);
    if (extension === 'md') links.push(...collectDocumentLinks(name, text, files));
  }
  return { documents, assets, links };
}

function summarizeModules(documents: CatalogDocument[]): { name: string; count: number }[] {
  const counts = new Map<string, number>();
  for (const doc of documents) counts.set(doc.module, (counts.get(doc.module) || 0) + 1);
  return [...counts].sort(([a], [b]) => compare(a, b)).map(([name, count]) => ({ name, count }));
}

async function copyGeneratedContent(sourceDir: string, publicDir: string, files: string[], owned: Set<string>): Promise<void> {
  for (const name of files) {
    const destination = path.join(publicDir, 'content', name);
    await mkdir(path.dirname(destination), { recursive: true });
    await copyFile(path.join(sourceDir, name), destination);
  }
  for (const name of owned) {
    if (files.includes(name)) continue;
    const destination = path.join(publicDir, 'content', name);
    if (await optionalStat(destination)) await unlink(destination);
  }
}

export async function buildCatalog({ sourceDir, publicDir = path.join(projectDir, 'public') }:
  { sourceDir: string; publicDir?: string }): Promise<{ catalog: Catalog; report: LinkReport }> {
  sourceDir = path.resolve(sourceDir);
  publicDir = path.resolve(publicDir);
  if (overlaps(sourceDir, publicDir) || overlaps(publicDir, sourceDir)) throw new Error('Source and output must not overlap');
  const files = await walk(sourceDir);
  await assertOutputPath(publicDir);
  const catalogPath = path.join(publicDir, 'catalog.json');
  const reportPath = path.join(publicDir, 'link-report.json');
  await assertOutputPath(catalogPath);
  await assertOutputPath(reportPath);
  const owned = await readOwnedOutput(catalogPath);
  await validateOutputFiles(publicDir, files, owned);
  const generatedAt = new Date().toISOString();
  const { documents, assets, links } = await indexFiles(sourceDir, files);
  const catalog: Catalog = { generatedAt, documents, modules: summarizeModules(documents), assets };
  const report: LinkReport = { generatedAt, summary: { total: links.length,
    resolved: links.filter((link) => link.status === 'resolved').length,
    broken: links.filter((link) => link.status === 'broken').length }, links };
  await copyGeneratedContent(sourceDir, publicDir, files, owned);
  await mkdir(publicDir, { recursive: true });
  await writeFile(catalogPath, `${JSON.stringify(catalog, null, 2)}\n`, 'utf8');
  await writeFile(reportPath, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
  return { catalog, report };
}

export interface WikiIndexConfig {
  applications: { id: string; label: string; source: string; base: string }[];
  layers: { id: string; label: string }[];
}

const safeSegment = /^[\w.-]+$/;

export function parseWikiConfig(text: string): WikiIndexConfig {
  const config = JSON.parse(text.replace(/^\uFEFF/, '')) as Partial<WikiIndexConfig>;
  const applications = config.applications || [];
  const layers = config.layers || [];
  if (!applications.length || !layers.length) throw new Error('wiki.config.json: informe ao menos uma aplicação e uma camada');
  const ids = new Set(applications.map((item) => item.id));
  if (ids.size !== applications.length) throw new Error('wiki.config.json: ids de aplicação duplicados');
  if (applications[0].base !== '' || applications.slice(1).some((item) => item.base !== `${item.id}/`)) {
    throw new Error('wiki.config.json: base deve ser "" na primeira aplicação e "<id>/" nas demais');
  }
  const segments = [...applications.flatMap((item) => [item.id, item.source]), ...layers.map((item) => item.id)];
  if (segments.some((segment) => !safeSegment.test(segment || '') || segment === '..')) {
    throw new Error('wiki.config.json: ids, pastas e camadas devem ser nomes simples, sem caminhos');
  }
  return { applications, layers };
}

if (process.argv[1] && pathToFileURL(path.resolve(process.argv[1])).href === import.meta.url) {
  (async () => {
    const { applications, layers } = parseWikiConfig(await readFile(path.join(projectDir, 'wiki.config.json'), 'utf8'));
    for (const { label, source, base } of applications) {
      for (const { id: layer } of layers) {
        const sourceDir = path.resolve(projectDir, source, layer);
        await mkdir(sourceDir, { recursive: true });
        const { catalog, report } = await buildCatalog({ sourceDir, publicDir: path.join(projectDir, 'public', base, layer) });
        console.log(`${label}/${layer}: ${catalog.documents.length} documentos; ${catalog.assets.length} assets; ${report.summary.broken} links quebrados.`);
      }
    }
  })().catch((error: unknown) => { console.error(error); process.exitCode = 1; });
}