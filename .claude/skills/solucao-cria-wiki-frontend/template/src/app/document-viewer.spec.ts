import { TestBed } from '@angular/core/testing';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { DocumentViewer } from './document-viewer';
import { WikiDocument, WikiLink, documentHref } from './wiki.models';

const { renderDiagram, initializeDiagram } = vi.hoisted(() => ({
  renderDiagram: vi.fn(async () => ({ svg: '<svg><text>Diagrama ALFA</text></svg>' })),
  initializeDiagram: vi.fn(),
}));
vi.mock('mermaid', () => ({ default: { initialize: initializeDiagram, render: renderDiagram } }));

const doc: WikiDocument = {
  id: 'Módulo/guia.md', title: 'Visão geral', module: 'Módulo', category: 'Arquitetura',
  excerpt: '', searchText: '', assetUrl: 'content/guia.md', extension: 'md', modifiedAt: '',
  headings: [{ id: 'visao-geral', text: 'Visão geral', level: 1 }],
};

describe('DocumentViewer', () => {
  beforeEach(async () => {
    renderDiagram.mockClear();
    initializeDiagram.mockClear();
    await TestBed.configureTestingModule({ imports: [DocumentViewer] }).compileComponents();
  });

  async function mount(source: string, links: WikiLink[] = [], extension = 'md') {
    const fixture = TestBed.createComponent(DocumentViewer);
    fixture.componentRef.setInput('doc', { ...doc, extension });
    fixture.componentRef.setInput('source', source);
    fixture.componentRef.setInput('links', links);
    fixture.detectChanges();
    await fixture.whenStable();
    await vi.waitFor(() => expect(fixture.nativeElement.querySelector('article')?.textContent).not.toBe(''));
    return fixture;
  }

  it('renderiza Markdown, tabelas e IDs do índice, removendo HTML perigoso', async () => {
    const fixture = await mount('# Visão geral\n\n**ALFA**\n\n| Campo | Tipo |\n| --- | --- |\n| CPF | Texto |\n\n<script>alert(1)</script><img src="x" onerror="alert(1)"><a href="javascript:alert(1)">X</a>');
    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelector('h1')?.id).toBe('visao-geral');
    expect(html.querySelector('strong')?.textContent).toBe('ALFA');
    expect(html.querySelector('table')?.textContent).toContain('CPF');
    expect(html.querySelector('script,[onerror],[href^="javascript:"]')).toBeNull();
  });

  it('mantém IDs únicos para títulos repetidos e títulos sem letras ou números', async () => {
    const fixture = await mount('# Visão geral\n\n## Visão geral\n\n## !!!\n\n## ???');
    const headings = [...(fixture.nativeElement as HTMLElement).querySelectorAll('h1,h2')];
    expect(headings.map((heading) => heading.id)).toEqual(['visao-geral', 'visao-geral-2', 'section', 'section-2']);
  });

  it('encaminha links internos para a wiki e sinaliza referências quebradas', async () => {
    const links: WikiLink[] = [{ source: doc.id, href: 'outro.md#secao', status: 'resolved', target: 'Módulo/outro.md', fragment: 'secao' }];
    const fixture = await mount('[Abrir](outro.md#secao) [Ausente](ausente.md) [Externo](https://example.com)', links);
    const internal = fixture.nativeElement.querySelector('a[data-document]') as HTMLAnchorElement;
    expect(internal.getAttribute('href')).toBe(documentHref('Módulo/outro.md', 'secao'));
    const navigate = vi.fn();
    fixture.componentInstance.navigate.subscribe(navigate);
    internal.click();
    expect(navigate).toHaveBeenCalledWith({ id: 'Módulo/outro.md', section: 'secao' });
    expect(fixture.nativeElement.querySelector('.broken-link')?.hasAttribute('href')).toBe(false);
    expect(fixture.nativeElement.querySelector('a[href^="https:"]')?.getAttribute('rel')).toBe('noopener noreferrer');
  });

  it('preserva fragmentos locais, anexos e links de email e telefone', async () => {
    const fixture = await mount('[Seção](#visao-geral) [Anexo](anexo.png) [Email](mailto:teste@example.com) [Telefone](tel:+551112345678)', [
      { source: doc.id, href: 'anexo.png', status: 'resolved', target: 'Módulo/anexo.png', url: 'content/M%C3%B3dulo/anexo.png' },
    ]);
    const root = fixture.nativeElement as HTMLElement;
    const section = root.querySelector<HTMLAnchorElement>('a[data-document]')!;
    expect(section.getAttribute('href')).toBe(documentHref(doc.id, 'visao-geral'));
    expect(section.dataset['section']).toBe('visao-geral');
    const asset = root.querySelector<HTMLAnchorElement>('a[target="_blank"]')!;
    expect(asset.getAttribute('href')).toBe('content/M%C3%B3dulo/anexo.png');
    expect(asset.rel).toBe('noopener noreferrer');
    expect(root.querySelector('a[href^="mailto:"]')).not.toBeNull();
    expect(root.querySelector('a[href^="tel:"]')).not.toBeNull();
    expect(root.querySelector('.broken-link')).toBeNull();
  });

  it('resolve imagens locais usando o relatório de referências', async () => {
    const fixture = await mount('![Tela](tela.png)', [{ source: doc.id, href: 'tela.png', status: 'resolved', target: 'Módulo/tela.png', url: 'content/M%C3%B3dulo/tela.png' }]);
    expect(fixture.nativeElement.querySelector('img')?.getAttribute('src')).toBe('content/M%C3%B3dulo/tela.png');
  });

  it('remove a origem de imagens não resolvidas e mantém carregamento lazy', async () => {
    const fixture = await mount('![Ausente](ausente.png)');
    const image = fixture.nativeElement.querySelector('img') as HTMLImageElement;
    expect(image.hasAttribute('src')).toBe(false);
    expect(image.loading).toBe('lazy');
    expect(image.alt).toBe('Ausente');
  });

  it('exibe TXT e DDL literalmente sem interpretar HTML', async () => {
    const fixture = await mount('<script>legado</script>\nCREATE TABLE ALFA;', [], 'ddl');
    expect(fixture.nativeElement.querySelector('script')).toBeNull();
    expect(fixture.nativeElement.querySelector('code')?.textContent).toContain('<script>legado</script>');
  });

  it('preserva a numeração e a linha vazia final de arquivos de origem', async () => {
    const fixture = await mount('linha 1\r\nlinha 2\r\n', [], 'txt');
    const lines = [...(fixture.nativeElement as HTMLElement).querySelectorAll<HTMLElement>('.source-line')];
    expect(lines.map((line) => line.id)).toEqual(['L1', 'L2', 'L3']);
    expect(lines.map((line) => line.textContent)).toEqual(['linha 1\n', 'linha 2\n', '']);
    expect(lines.map((line) => line.dataset['line'])).toEqual(['1', '2', '3']);
  });

  it('converte blocos Mermaid em SVG', async () => {
    const fixture = await mount('```mermaid\nflowchart LR\nA-->B\n```');
    await vi.waitFor(() => expect(fixture.nativeElement.querySelector('.mermaid-diagram svg')).not.toBeNull());
    expect(renderDiagram).toHaveBeenCalledWith(expect.any(String), 'flowchart LR\nA-->B\n');
    expect(initializeDiagram).toHaveBeenCalledWith(expect.objectContaining({ htmlLabels: false, securityLevel: 'strict' }));
  });

  it('sanitiza o SVG retornado pelo renderizador de diagramas', async () => {
    renderDiagram.mockResolvedValueOnce({ svg: '<svg><script>alert(1)</script><text onclick="alert(1)">Seguro</text></svg>' });
    const fixture = await mount('```mermaid\nflowchart LR\nA-->B\n```');
    await vi.waitFor(() => expect(fixture.nativeElement.querySelector('.mermaid-diagram svg')).not.toBeNull());
    expect(fixture.nativeElement.querySelector('svg script,svg [onclick]')).toBeNull();
    expect(fixture.nativeElement.querySelector('svg text')?.textContent).toBe('Seguro');
  });

  it('não insere um diagrama antigo depois de trocar o documento', async () => {
    let finishDiagram!: (value: { svg: string }) => void;
    const pending = new Promise<{ svg: string }>((resolve) => { finishDiagram = resolve; });
    renderDiagram.mockReturnValueOnce(pending);
    const fixture = TestBed.createComponent(DocumentViewer);
    fixture.componentRef.setInput('doc', doc);
    fixture.componentRef.setInput('source', '```mermaid\nflowchart LR\nA-->B\n```');
    fixture.detectChanges();
    await vi.waitFor(() => expect(renderDiagram).toHaveBeenCalledOnce());
    fixture.componentRef.setInput('source', '# Documento atual');
    fixture.detectChanges();
    await vi.waitFor(() => expect(fixture.nativeElement.querySelector('h1')?.textContent).toBe('Documento atual'));
    finishDiagram({ svg: '<svg><text>Diagrama antigo</text></svg>' });
    await pending;
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('.mermaid-diagram')).toBeNull();
    expect(fixture.nativeElement.querySelector('article')?.textContent).toBe('Documento atual\n');
    expect(fixture.componentInstance.diagramWarning()).toBe(false);
  });

  it('preserva a definição se a inicialização do Mermaid falhar', async () => {
    initializeDiagram.mockImplementationOnce(() => { throw new Error('inicialização'); });
    const fixture = await mount('```mermaid\nflowchart LR\nA-->B\n```');
    await vi.waitFor(() => expect(fixture.componentInstance.diagramWarning()).toBe(true));
    expect(fixture.nativeElement.querySelector('code')?.textContent).toContain('flowchart LR');
    expect(renderDiagram).not.toHaveBeenCalled();
  });

  it('preserva a definição e informa erro de diagrama inválido', async () => {
    renderDiagram.mockRejectedValueOnce(new Error('invalid'));
    const fixture = await mount('```mermaid\ninválido\n```');
    await vi.waitFor(() => expect(fixture.componentInstance.diagramWarning()).toBe(true));
    expect(fixture.nativeElement.querySelector('code')?.textContent).toContain('inválido');
  });

  it('resolve fragmentos acentuados percent-encoded pelo Markdown', async () => {
    const fixture = await mount('[Questão](questions.md#decisão)', [{ source: doc.id, href: 'questions.md#decisão', status: 'resolved', target: 'Módulo/questions.md', fragment: 'decisão' }]);
    expect(fixture.nativeElement.querySelector('a[data-document]')?.getAttribute('href')).toBe(documentHref('Módulo/questions.md', 'decisão'));
    expect(fixture.nativeElement.querySelector('.broken-link')).toBeNull();
  });

  it('tolera escapes inválidos em referências legadas e sinaliza o link quebrado', async () => {
    const fixture = await mount('[Legado](%ZZ.md)', [{ source: doc.id, href: '%ZZ.md', status: 'broken' }]);
    const anchor = fixture.nativeElement.querySelector('a') as HTMLAnchorElement;
    expect(anchor.textContent).toBe('Legado');
    expect(anchor.classList.contains('broken-link')).toBe(true);
    expect(anchor.hasAttribute('href')).toBe(false);
  });

  it('destaca as linhas citadas em arquivos de origem', async () => {
    const fixture = await mount('linha 1\nlinha 2\nlinha 3', [], 'txt');
    fixture.componentRef.setInput('section', 'L2-L3');
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelectorAll('.cited-line')).toHaveLength(2);
    expect(fixture.nativeElement.querySelector('#L2')?.textContent).toBe('linha 2\n');
  });

  it('abre o código-fonte de um Markdown quando a referência cita uma linha', async () => {
    const fixture = await mount('# Título\n\nConteúdo original');
    fixture.componentRef.setInput('section', 'L3');
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('#L3')?.textContent).toBe('Conteúdo original');
    expect(fixture.nativeElement.querySelector('.cited-line')?.id).toBe('L3');
  });
});