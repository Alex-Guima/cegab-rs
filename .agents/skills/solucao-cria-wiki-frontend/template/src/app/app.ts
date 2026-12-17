import { Component, computed, HostListener, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { DocumentViewer } from './document-viewer';
import { WIKI_CONFIG } from './wiki.config';
import { documentHref, normalizeSearch, WikiCatalog, WikiDocument, WikiLinkReport } from './wiki.models';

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

@Component({
  imports: [DocumentViewer],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App implements OnInit, OnDestroy {
  readonly catalog = signal<WikiCatalog | null>(null);
  readonly report = signal<WikiLinkReport | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly documentError = signal('');
  readonly documentLoading = signal(false);
  readonly selected = signal<WikiDocument | null>(null);
  readonly source = signal('');
  readonly section = signal('');
  readonly module = signal('');
  readonly category = signal('');
  readonly query = signal('');
  readonly limit = signal(30);
  readonly copied = signal(false);
  readonly config = inject(WIKI_CONFIG);
  readonly socialPrograms = this.config.applications;
  readonly layers = this.config.layers;
  readonly defaultApplication = this.socialPrograms[0].id;
  readonly defaultLayer = this.layers[0].id;
  readonly layerNames = this.layers.map((item) => item.label).join(', ').replace(/, ([^,]*)$/, ' ou $1');
  readonly application = signal('');
  readonly layer = signal('');
  readonly current = computed(() => this.socialPrograms.find((item) => item.id === this.application()) || this.socialPrograms[0]);
  readonly currentLayer = computed(() => this.layers.find((item) => item.id === this.layer()) || this.layers[0]);
  readonly communitiesOpen = signal(false);
  readonly programsOpen = signal(false);
  readonly switching = signal(false);
  readonly layersOpen = signal(true);
  readonly modules = computed(() => this.catalog()?.modules || []);
  readonly categories = computed(() => [...new Set(this.catalog()?.documents.map((doc) => doc.category) || [])]
    .sort((a, b) => a.localeCompare(b, 'pt-BR')));
  readonly filtered = computed(() => {
    const terms = normalizeSearch(this.query()).trim().split(/\s+/).filter(Boolean);
    return (this.catalog()?.documents || []).filter((doc) =>
      (!this.module() || doc.module === this.module()) && (!this.category() || doc.category === this.category())
      && terms.every((term) => normalizeSearch(`${doc.title} ${doc.id} ${doc.category} ${doc.searchText}`).includes(term)));
  });
  readonly visible = computed(() => this.filtered().slice(0, this.limit()));
  readonly documentLinks = computed(() => this.report()?.links.filter((link) => link.source === this.selected()?.id) || []);
  readonly href = (id: string, heading = ''): string => {
    const href = documentHref(id, heading);
    const params = new URLSearchParams();
    if (this.application() !== this.defaultApplication) params.set('app', this.application());
    if (this.layer() !== this.defaultLayer) params.set('layer', this.layer());
    return params.size ? `#${params}&${href.slice(1)}` : href;
  };
  private request?: AbortController;
  private catalogRequest = new AbortController();
  private loadedKey: string | null = null;

  ngOnInit(): void { void this.loadCatalog(); }

  ngOnDestroy(): void {
    this.request?.abort();
    this.catalogRequest.abort();
  }

  private applicationFromLocation(): string {
    const params = new URLSearchParams(window.location.hash.slice(1));
    const id = params.get('app');
    if (id) return this.socialPrograms.some((item) => item.id === id) ? id : '';
    return params.toString() ? this.defaultApplication : '';
  }

  private layerFromLocation(): string {
    const params = new URLSearchParams(window.location.hash.slice(1));
    const id = params.get('layer');
    if (id) return this.layers.some((item) => item.id === id) ? id : '';
    return params.has('app') ? '' : this.defaultLayer;
  }

  async loadCatalog(): Promise<void> {
    this.catalogRequest.abort();
    const catalogRequest = this.catalogRequest = new AbortController();
    const application = this.applicationFromLocation();
    const layer = this.layerFromLocation();
    this.loadedKey = `${application}/${layer}`;
    this.application.set(application);
    this.layer.set(layer);
    this.loading.set(true);
    this.error.set('');
    this.catalog.set(null);
    this.report.set(null);
    try {
      if (!application || !layer) {
        await this.readLocation();
        return;
      }
      const base = `${this.current().base}${layer}/`;
      const [catalogResponse, reportResponse] = await Promise.all([
        fetch(`${base}catalog.json`, { signal: catalogRequest.signal }),
        fetch(`${base}link-report.json`, { signal: catalogRequest.signal }),
      ]);
      if (!catalogResponse.ok || !reportResponse.ok) throw new Error('Catálogo indisponível');
      const catalog: WikiCatalog = await catalogResponse.json();
      const report: WikiLinkReport = await reportResponse.json();
      if (catalogRequest.signal.aborted) return;
      this.catalog.set({ ...catalog, documents: catalog.documents.map((doc) => ({ ...doc, assetUrl: base + doc.assetUrl })) });
      this.report.set(report);
      await this.readLocation();
    } catch {
      if (!catalogRequest.signal.aborted) this.error.set(`Não foi possível carregar os documentos de ${this.current().source}. Verifique a indexação do conteúdo e tente novamente.`);
    } finally {
      if (!catalogRequest.signal.aborted) this.loading.set(false);
    }
  }

  @HostListener('window:hashchange')
  @HostListener('window:popstate')
  async readLocation(): Promise<void> {
    const params = new URLSearchParams(window.location.hash.slice(1));
    const id = params.get('doc');
    const application = this.applicationFromLocation();
    if (this.loadedKey !== null && `${application}/${this.layerFromLocation()}` !== this.loadedKey) {
      this.request?.abort();
      this.selected.set(null);
      return this.loadCatalog();
    }
    this.applyLocation(params, application);
    if (!id) {
      this.clearDocument(application);
      return;
    }
    return this.loadDocument(id);
  }

  private applyLocation(params: URLSearchParams, application: string): void {
    this.application.set(application);
    if (application) {
      this.communitiesOpen.set(true);
      this.programsOpen.set(true);
    }
    this.module.set(params.get('module') || '');
    this.query.set(params.get('q') || '');
    this.category.set(params.get('category') || '');
    this.limit.set(Math.max(30, Number(params.get('limit')) || 30));
    this.section.set(params.get('section') || '');
  }

  private clearDocument(application: string): void {
    this.request?.abort();
    this.selected.set(null);
    this.source.set('');
    this.documentLoading.set(false);
    this.documentError.set('');
    document.title = application ? `${this.current().label} · Wiki documental` : 'Wiki documental';
  }

  private async loadDocument(id: string): Promise<void> {
    const doc = this.catalog()?.documents.find((item) => item.id === id);
    if (!doc) {
      this.request?.abort();
      this.selected.set(null);
      this.documentLoading.set(false);
      this.documentError.set(`Documento não encontrado no catálogo de ${this.current().source}.`);
      return;
    }
    if (this.selected()?.id === id && !this.documentError()) return;
    this.request?.abort();
    const request = this.request = new AbortController();
    this.selected.set(doc);
    this.source.set('');
    this.copied.set(false);
    this.documentLoading.set(true);
    this.documentError.set('');
    document.title = `${doc.title} · ${this.current().label} Wiki`;
    try {
      const response = await fetch(doc.assetUrl, { signal: request.signal });
      if (!response.ok) throw new Error('Documento indisponível');
      const bytes = await response.arrayBuffer();
      if (request.signal.aborted) return;
      this.source.set(this.decodeDocument(bytes));
    } catch {
      if (!request.signal.aborted) this.documentError.set('Não foi possível abrir este documento. Tente novamente.');
    } finally {
      if (!request.signal.aborted) this.documentLoading.set(false);
    }
  }

  private decodeDocument(bytes: ArrayBuffer): string {
    try { return new TextDecoder('utf-8', { fatal: true }).decode(bytes); }
    catch {
      const data = new Uint8Array(bytes);
      return looksLikeEbcdic(data) ? decodeEbcdic(data) : decodeWindows1252(data);
    }
  }

  openDocument(id: string, section = '', event?: MouseEvent): void {
    if (event && (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey)) return;
    event?.preventDefault();
    const params = this.catalogParams();
    params.set('doc', id);
    if (section) params.set('section', section);
    window.history.pushState(null, '', `#${params}`);
    void this.readLocation();
    if (!section) window.scrollTo?.({ top: 0 });
  }

  toggleCommunities(): void { this.communitiesOpen.update((open) => !open); }

  togglePrograms(): void { this.programsOpen.update((open) => !open); }

  async toggleApplication(id: string): Promise<void> {
    if (this.application() === id) {
      this.layersOpen.update((open) => !open);
      return;
    }
    this.layersOpen.set(true);
    await this.openApplication(id);
  }

  async openApplication(id: string, layer = ''): Promise<void> {
    if (this.switching()) return;
    this.switching.set(true);
    try {
      this.application.set(id);
      this.layer.set(layer);
      await this.showModule();
      await new Promise<void>((resolve) => requestAnimationFrame(() => setTimeout(resolve)));
    } finally {
      this.switching.set(false);
    }
  }

  showModule(name = ''): Promise<void> {
    if (!this.application()) this.application.set(this.defaultApplication);
    this.module.set(name);
    this.query.set('');
    this.category.set('');
    this.limit.set(30);
    return this.goToCatalog();
  }

  search(value: string): void {
    this.query.set(value);
    this.limit.set(30);
    this.goToCatalog(!this.selected());
  }

  changeCategory(value: string): void {
    this.category.set(value);
    this.limit.set(30);
    this.goToCatalog();
  }

  private catalogParams(): URLSearchParams {
    const params = new URLSearchParams();
    if (this.application()) {
      params.set('app', this.application());
      if (this.layer()) params.set('layer', this.layer());
    }
    if (this.module()) params.set('module', this.module());
    if (this.query()) params.set('q', this.query());
    if (this.category()) params.set('category', this.category());
    if (this.limit() > 30) params.set('limit', String(this.limit()));
    return params;
  }

  showMore(): void {
    this.limit.update((limit) => limit + 30);
    this.goToCatalog(true);
  }

  skipToContent(event: MouseEvent): void {
    event.preventDefault();
    document.getElementById('main-content')?.focus();
  }

  private goToCatalog(replace = false): Promise<void> {
    const params = this.catalogParams().toString();
    const url = window.location.pathname + window.location.search + (params ? `#${params}` : '');
    if (replace) window.history.replaceState(null, '', url);
    else window.history.pushState(null, '', url);
    return this.readLocation();
  }

  async copyLink(): Promise<void> {
    try { await navigator.clipboard.writeText(window.location.href); this.copied.set(true); }
    catch { this.copied.set(false); }
  }
}
