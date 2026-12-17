import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { App } from './app';
import { WIKI_CONFIG, WikiConfig } from './wiki.config';
import { documentHref, WikiCatalog, WikiDocument } from './wiki.models';

const testConfig: WikiConfig = {
  portalTitle: 'ALFA', organization: 'CAIXA', subtitle: 'Base de Conhecimento', brandMark: 'A',
  menu: { group: 'Comunidades', subgroup: 'Programas Sociais' },
  applications: [
    { id: 'alfa', label: 'ALFA', source: '_alfa_sdd', base: '' },
    { id: 'beta', label: 'BETA', source: '_beta_sdd', base: 'beta/' },
  ],
  layers: [
    { id: 'legado', label: 'Sistema legado' },
    { id: 'frontend', label: 'Frontend' },
    { id: 'backend', label: 'Backend' },
  ],
};

const architecture: WikiDocument = {
  id: 'Consulta Beneficio Conta/architecture.md', title: 'Arquitetura ALFA',
  module: 'Consulta Beneficio Conta', category: 'Arquitetura', excerpt: 'Consulta de benefício',
  searchText: 'arquitetura consulta beneficio cpf', assetUrl: 'content/Consulta%20Beneficio%20Conta/architecture.md',
  extension: 'md', headings: [{ id: 'arquitetura-alfa', text: 'Arquitetura ALFA', level: 1 }], modifiedAt: '',
};
const legacy: WikiDocument = {
  ...architecture, id: 'Credito Conta/CA-GEN/AB13.txt', title: 'AB13', module: 'Credito Conta',
  category: 'Legado', searchText: 'programa ab13 acao', extension: 'txt', headings: [], assetUrl: 'content/Credito%20Conta/CA-GEN/AB13.txt',
};
const catalog: WikiCatalog = {
  generatedAt: '', documents: [architecture, legacy], assets: [],
  modules: [{ name: architecture.module, count: 1 }, { name: legacy.module, count: 1 }],
};

describe('App', () => {
  beforeEach(async () => {
    window.history.replaceState(null, '', '/#app=alfa&layer=legado');
    vi.stubGlobal('scrollTo', vi.fn());
    vi.stubGlobal('fetch', vi.fn(async (input: string) => {
      const url = input.replace(/^legado\//, '');
      if (url === 'catalog.json') return new Response(JSON.stringify(catalog));
      if (url === 'link-report.json') return new Response(JSON.stringify({ summary: { total: 0, resolved: 0, broken: 0 }, links: [] }));
      if (url === architecture.assetUrl) return new Response('# Arquitetura ALFA\n\nDocumento de origem.');
      if (url === legacy.assetUrl) return new Response(Uint8Array.from([0x41, 0xe7, 0xe3, 0x6f]));
      return new Response('', { status: 404 });
    }));
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [{ provide: WIKI_CONFIG, useValue: testConfig }],
    }).compileComponents();
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.unstubAllGlobals();
    window.history.replaceState(null, '', '/');
  });

  async function mount() {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    await vi.waitFor(() => expect(fixture.componentInstance.loading()).toBe(false));
    fixture.detectChanges();
    return fixture;
  }

  it('abre a documentação ALFA pelo menu configurado Comunidades › Programas Sociais', async () => {
    window.history.replaceState(null, '', '/');
    const fixture = await mount();
    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelector('h1')?.textContent).toContain('Selecione uma aplicação');
    expect(html.querySelector('.brand')?.getAttribute('aria-label')).toBe('Início da wiki ALFA');
    expect(html.querySelector('.brand-mark')?.textContent).toBe('A');
    expect(html.querySelector('.primary-button')?.textContent).toBe('Abrir ALFA');
    expect(html.querySelector('.search-box')).toBeNull();
    const toggles = () => [...html.querySelectorAll<HTMLButtonElement>('.menu-toggle')];
    expect(toggles()[0].textContent).toContain('Comunidades');
    toggles()[0].click();
    fixture.detectChanges();
    expect(toggles()[1].textContent).toContain('Programas Sociais');
    toggles()[1].click();
    fixture.detectChanges();
    const alfa = [...html.querySelectorAll<HTMLButtonElement>('.submenu .module-link')].find((b) => b.textContent?.trim() === 'ALFA');
    alfa!.click();
    fixture.detectChanges();
    expect(new URLSearchParams(window.location.hash.slice(1)).get('app')).toBe('alfa');
    expect(html.querySelector('.search-box')).toBeNull();
    expect(html.textContent).toContain('Selecione uma camada');
    expect(html.textContent).toContain('Escolha Sistema legado, Frontend ou Backend no menu');
    expect(html.querySelector('[aria-label="Camadas ALFA"]')).not.toBeNull();
    await fixture.componentInstance.toggleApplication('alfa');
    fixture.detectChanges();
    expect(html.querySelector('[aria-label="Camadas ALFA"]')).toBeNull();
    await fixture.componentInstance.toggleApplication('alfa');
    fixture.detectChanges();
    expect(html.querySelector('[aria-label="Camadas ALFA"]')).not.toBeNull();
    toggles()[0].click();
    expect(fixture.componentInstance.communitiesOpen()).toBe(false);
    fixture.componentInstance.togglePrograms();
    expect(fixture.componentInstance.programsOpen()).toBe(false);
  });

  it('carrega o catálogo vazio do BETA e volta ao ALFA', async () => {
    vi.mocked(fetch).mockImplementation(async (url) => {
      if (url === 'beta/legado/catalog.json') return new Response(JSON.stringify({ generatedAt: '', documents: [], assets: [], modules: [] }));
      if (url === 'beta/legado/link-report.json') return new Response(JSON.stringify({ summary: { total: 0, resolved: 0, broken: 0 }, links: [] }));
      if (url === 'legado/catalog.json') return new Response(JSON.stringify(catalog));
      if (url === 'backend/catalog.json') return new Response(JSON.stringify({ generatedAt: '', documents: [], assets: [], modules: [] }));
      return new Response(JSON.stringify({ summary: { total: 0, resolved: 0, broken: 0 }, links: [] }));
    });
    const fixture = await mount();
    const app = fixture.componentInstance;
    const opening = app.openApplication('beta', 'legado');
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    expect(app.switching()).toBe(true);
    expect(html.querySelector('.busy-overlay')?.textContent).toContain('Carregando BETA');
    await app.openApplication('alfa', 'legado');
    await opening;
    expect(app.switching()).toBe(false);
    expect(app.loading()).toBe(false);
    fixture.detectChanges();
    expect(html.querySelector('.busy-overlay')).toBeNull();
    expect(new URLSearchParams(window.location.hash.slice(1)).get('app')).toBe('beta');
    expect(html.querySelector('h1')?.textContent).toContain('Documentação BETA');
    expect(html.textContent).toContain('_beta_sdd');
    expect(html.textContent).toContain('Nenhum documento encontrado');
    expect(app.href('a.md')).toBe('#app=beta&doc=a.md');
    await app.openApplication('alfa', 'legado');
    expect(app.catalog()?.documents).toHaveLength(2);
    expect(app.visible()[0].assetUrl).toBe(`legado/${architecture.assetUrl}`);
    expect(app.href('a.md')).toBe('#doc=a.md');
    fixture.detectChanges();
    expect(html.textContent).toContain('EXPLORAR DOCUMENTAÇÃO');
    await app.toggleApplication('alfa');
    fixture.detectChanges();
    expect(html.textContent).not.toContain('EXPLORAR DOCUMENTAÇÃO');
    await app.toggleApplication('alfa');
    fixture.detectChanges();
    const backend = [...html.querySelectorAll<HTMLButtonElement>('.module-link')].find((item) => item.textContent?.trim() === 'Backend');
    backend?.click();
    await vi.waitFor(() => expect(app.switching()).toBe(false));
    fixture.detectChanges();
    expect(app.layer()).toBe('backend');
    expect(app.catalog()?.documents).toHaveLength(0);
    expect(html.textContent).toContain('ALFA / Backend');
    expect(app.href('a.md')).toBe('#layer=backend&doc=a.md');
    window.history.replaceState(null, '', '/#app=alfa&layer=invalida');
    await app.readLocation();
    expect(app.layer()).toBe('');
    await app.openApplication('alfa');
    fixture.detectChanges();
    expect(app.catalog()).toBeNull();
    expect(html.textContent).toContain('Selecione uma camada');
  });

  it('exibe o catálogo ALFA em vez da página inicial do Angular', async () => {
    window.history.replaceState(null, '', '/#app=alfa&layer=legado');
    const fixture = await mount();
    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelector('h1')?.textContent).toContain('Documentação ALFA');
    expect(html.textContent).toContain('Consulta Beneficio Conta');
    expect(html.textContent).toContain('_alfa_sdd');
    expect(html.querySelectorAll('.document-row')).toHaveLength(2);
    expect(html.textContent).not.toContain('Hello, ');
    expect(html.querySelector('a[href*="angular.dev"]')).toBeNull();
  });

  it('filtra por conteúdo sem acentos, módulo e categoria', async () => {
    const { componentInstance: app } = await mount();
    app.search('BENEFÍCIO CPF');
    expect(app.filtered().map((doc) => doc.id)).toEqual([architecture.id]);
    app.showModule(legacy.module);
    expect(app.filtered().map((doc) => doc.id)).toEqual([legacy.id]);
    app.changeCategory('Arquitetura');
    expect(app.filtered()).toHaveLength(0);
    app.showModule();
    expect(app.filtered()).toHaveLength(2);
  });

  it('amplia o limite e preserva os filtros no endereço compartilhável', async () => {
    const { componentInstance: app } = await mount();
    app.showModule(architecture.module);
    app.changeCategory('Arquitetura');
    app.search('CPF');
    app.showMore();
    const params = new URLSearchParams(window.location.hash.slice(1));
    expect(app.limit()).toBe(60);
    expect(params.get('limit')).toBe('60');
    expect(params.get('module')).toBe(architecture.module);
    expect(params.get('category')).toBe('Arquitetura');
    expect(params.get('q')).toBe('CPF');
    expect(app.visible().map((item) => item.id)).toEqual([architecture.id]);
  });

  it.each([true, false])('informa o resultado da cópia do link: sucesso=%s', async (success) => {
    const { componentInstance: app } = await mount();
    const writeText = vi.fn(async () => {
      if (!success) throw new Error('Clipboard indisponível');
    });
    vi.stubGlobal('navigator', Object.create(navigator, { clipboard: { value: { writeText } } }));
    app.copied.set(!success);
    await app.copyLink();
    expect(writeText).toHaveBeenCalledExactlyOnceWith(window.location.href);
    expect(app.copied()).toBe(success);
  });

  it('abre um documento usando o link compartilhável e renderiza sua origem', async () => {
    window.history.replaceState(null, '', documentHref(architecture.id));
    const fixture = await mount();
    await fixture.whenStable();
    expect(fixture.componentInstance.selected()?.id).toBe(architecture.id);
    expect(fixture.componentInstance.source()).toContain('Documento de origem.');
    expect(fixture.nativeElement.querySelector('.markdown-body')?.textContent).toContain('Documento de origem.');
    expect(fixture.nativeElement.querySelector('a[download]')?.getAttribute('href')).toBe(`legado/${architecture.assetUrl}`);
  });

  it('decodifica texto legado Windows-1252', async () => {
    window.history.replaceState(null, '', documentHref(legacy.id));
    const fixture = await mount();
    expect(fixture.componentInstance.source()).toBe('Ação');
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('pre code')?.textContent).toBe('Ação');
  });

  it.each([
    { encoding: 'UTF-8', bytes: new TextEncoder().encode('Ação — €') },
    { encoding: 'Windows-1252', bytes: Uint8Array.from([0x41, 0xe7, 0xe3, 0x6f, 0x20, 0x97, 0x20, 0x80]) },
  ])('preserva acentos e símbolos ao carregar documento $encoding', async ({ bytes }) => {
    const { componentInstance: app } = await mount();
    vi.mocked(fetch).mockResolvedValueOnce(new Response(bytes));
    app.openDocument(architecture.id);
    await vi.waitFor(() => expect(app.documentLoading()).toBe(false));
    expect(app.source()).toBe('Ação — €');
    expect(app.documentError()).toBe('');
    expect(app.selected()?.id).toBe(architecture.id);
  });

  it('decodifica fonte EBCDIC IBM-1047 em linhas de 80 colunas', async () => {
    const record = (bytes: number[]): number[] => [...bytes, ...new Array<number>(80 - bytes.length).fill(0x40)];
    const { componentInstance: app } = await mount();
    vi.mocked(fetch).mockResolvedValueOnce(new Response(Uint8Array.from([...record([0xc1, 0x68, 0x66, 0xd6]), ...record([0xc6, 0xc9, 0xd4, 0x4b])])));
    app.openDocument(architecture.id);
    await vi.waitFor(() => expect(app.documentLoading()).toBe(false));
    expect(app.source()).toBe('AÇÃO\nFIM.');
  });

  it('volta à biblioteca e restaura um documento pelo histórico', async () => {
    const fixture = await mount();
    fixture.componentInstance.openDocument(architecture.id);
    await vi.waitFor(() => expect(fixture.componentInstance.documentLoading()).toBe(false));
    expect(fixture.componentInstance.selected()?.id).toBe(architecture.id);
    fixture.componentInstance.showModule();
    expect(fixture.componentInstance.selected()).toBeNull();
    window.history.replaceState(null, '', documentHref(legacy.id));
    window.dispatchEvent(new PopStateEvent('popstate'));
    await vi.waitFor(() => expect(fixture.componentInstance.source()).toBe('Ação'));
  });

  it('mostra erro para documento inexistente sem fabricar conteúdo', async () => {
    window.history.replaceState(null, '', documentHref('inexistente.md'));
    const fixture = await mount();
    expect(fixture.componentInstance.selected()).toBeNull();
    expect(fixture.nativeElement.textContent).toContain('Documento não encontrado');
  });

  it('permite recuperar uma falha ao carregar o catálogo', async () => {
    // Native async rejection matches fetch and avoids an eagerly rejected ZoneAwarePromise.
    vi.mocked(fetch).mockImplementationOnce(async () => { throw new Error('rede'); });
    window.history.replaceState(null, '', '/#app=alfa&layer=legado');
    const fixture = await mount();
    fixture.componentInstance.application.set('alfa');
    fixture.detectChanges();
    expect(fixture.componentInstance.error()).toContain('_alfa_sdd');
    expect(fixture.nativeElement.querySelector('[role="alert"]')).not.toBeNull();
    await fixture.componentInstance.loadCatalog();
    expect(fixture.componentInstance.error()).toBe('');
    expect(fixture.componentInstance.catalog()?.documents).toHaveLength(2);
  });

  it('sinaliza falha de leitura e permite tentar abrir o documento novamente', async () => {
    const fixture = await mount();
    vi.mocked(fetch).mockResolvedValueOnce(new Response('', { status: 404 }));
    fixture.componentInstance.openDocument(architecture.id);
    await vi.waitFor(() => expect(fixture.componentInstance.documentError()).toContain('Não foi possível abrir'));
    await fixture.componentInstance.readLocation();
    expect(fixture.componentInstance.documentError()).toBe('');
    expect(fixture.componentInstance.source()).toContain('Documento de origem.');
  });

  it('restaura os filtros por URL e não cria uma entrada por letra digitada', async () => {
    const fixture = await mount();
    fixture.componentInstance.showModule(architecture.module);
    fixture.componentInstance.changeCategory('Arquitetura');
    const historyLength = window.history.length;
    fixture.componentInstance.search('CPF');
    fixture.componentInstance.search('BENEFÍCIO CPF');
    expect(window.history).toHaveLength(historyLength);
    const filteredUrl = window.location.href;
    fixture.componentInstance.showModule();
    window.history.replaceState(null, '', filteredUrl);
    window.dispatchEvent(new PopStateEvent('popstate'));
    expect(fixture.componentInstance.module()).toBe(architecture.module);
    expect(fixture.componentInstance.category()).toBe('Arquitetura');
    expect(fixture.componentInstance.query()).toBe('BENEFÍCIO CPF');
    expect(fixture.componentInstance.filtered().map((item) => item.id)).toEqual([architecture.id]);
  });

  it('pula para o conteúdo sem perder o documento aberto', async () => {
    window.history.replaceState(null, '', documentHref(architecture.id));
    const fixture = await mount();
    const url = window.location.href;
    (fixture.nativeElement.querySelector('.skip-link') as HTMLAnchorElement).click();
    expect(window.location.href).toBe(url);
    expect(fixture.componentInstance.selected()?.id).toBe(architecture.id);
    expect(document.activeElement?.id).toBe('main-content');
  });
});

describe('WIKI_CONFIG', () => {
  it('carrega por padrão o wiki.config.json do projeto', () => {
    const config = TestBed.inject(WIKI_CONFIG);
    expect(config.portalTitle).toBeTruthy();
    expect(config.applications.length).toBeGreaterThan(0);
    expect(config.applications[0].base).toBe('');
    expect(config.layers.length).toBeGreaterThan(0);
    TestBed.resetTestingModule();
  });
});
