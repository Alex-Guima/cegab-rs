import { Component, ElementRef, input, OnChanges, OnDestroy, output, signal, viewChild } from '@angular/core';
import DOMPurify from 'dompurify';
import { Marked } from 'marked';
import { documentHref, normalizeSearch, WikiDocument, WikiLink } from './wiki.models';

@Component({
  selector: 'wiki-document-viewer',
  template: `
    @if (diagramWarning()) {
      <p class="notice" role="status">Um diagrama não pôde ser desenhado. A definição original foi mantida para consulta.</p>
    }
    <article #content class="markdown-body" (click)="handleClick($event)"></article>
  `,
})
export class DocumentViewer implements OnChanges, OnDestroy {
  readonly source = input.required<string>();
  readonly doc = input.required<WikiDocument>();
  readonly links = input<WikiLink[]>([]);
  readonly section = input('');
  readonly navigate = output<{ id: string; section: string }>();
  readonly diagramWarning = signal(false);
  private readonly content = viewChild.required<ElementRef<HTMLElement>>('content');
  private revision = 0;
  private destroyed = false;

  ngOnChanges(): void {
    const revision = ++this.revision;
    void Promise.resolve().then(async () => {
      if (!this.destroyed && revision === this.revision) await this.render(revision);
    });
  }

  ngOnDestroy(): void {
    this.destroyed = true;
    this.revision++;
  }

  handleClick(event: MouseEvent): void {
    if (event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    const target = event.target instanceof Element ? event.target.closest<HTMLAnchorElement>('a[data-document]') : null;
    if (target) {
      event.preventDefault();
      this.navigate.emit({ id: target.dataset['document']!, section: target.dataset['section'] || '' });
    }
  }

  private async render(revision: number): Promise<void> {
    const root = this.content().nativeElement;
    const doc = this.doc();
    this.diagramWarning.set(false);
    const citedLines = /^L(\d+)(?:-L?(\d+))?$/i.exec(this.section());
    if (doc.extension !== 'md' || citedLines) {
      this.renderSource(root, citedLines);
      return;
    }
    const parser = new Marked({ gfm: true, breaks: false });
    const html = await parser.parse(this.source());
    if (this.destroyed || revision !== this.revision) return;
    root.innerHTML = DOMPurify.sanitize(html, { ADD_ATTR: ['target'], FORBID_TAGS: ['style', 'form', 'input'] });
    this.assignHeadingIds(root, doc);
    this.rewriteAnchors(root, doc);
    this.rewriteImages(root);
    this.scrollToSection(root);
    await this.renderDiagrams(root, revision);
  }

  private renderSource(root: HTMLElement, citedLines: RegExpExecArray | null): void {
    const pre = document.createElement('pre');
    pre.className = 'source-code';
    const code = document.createElement('code');
    this.source().split(/\r?\n/).forEach((text, index, lines) => {
      const line = document.createElement('span');
      const number = index + 1;
      line.id = `L${number}`;
      line.className = 'source-line';
      line.dataset['line'] = String(number);
      line.textContent = text + (index < lines.length - 1 ? '\n' : '');
      if (citedLines && number >= Number(citedLines[1]) && number <= Number(citedLines[2] || citedLines[1])) {
        line.classList.add('cited-line');
      }
      code.append(line);
    });
    pre.append(code);
    root.replaceChildren(pre);
    this.scrollToSection(root);
  }

  private assignHeadingIds(root: HTMLElement, doc: WikiDocument): void {
    const used = new Set<string>();
    root.querySelectorAll<HTMLElement>('h1,h2,h3,h4,h5,h6').forEach((heading, index) => {
      const base = normalizeSearch(heading.textContent || '').match(/[\p{L}\p{N}]+/gu)?.join('-') || 'section';
      let id = base;
      let suffix = 2;
      while (used.has(id)) id = `${base}-${suffix++}`;
      used.add(id);
      heading.id = doc.headings[index]?.id || id;
    });
  }

  private rewriteAnchors(root: HTMLElement, doc: WikiDocument): void {
    root.querySelectorAll<HTMLAnchorElement>('a[href]').forEach((anchor) => {
      const href = anchor.getAttribute('href') || '';
      const resolved = this.links().find((link) => this.canonicalHref(link.href) === this.canonicalHref(href));
      if (resolved?.status === 'resolved' && resolved.target) {
        if (/\.(md|txt|ddl)$/i.test(resolved.target)) {
          anchor.href = documentHref(resolved.target, resolved.fragment);
          anchor.dataset['document'] = resolved.target;
          anchor.dataset['section'] = resolved.fragment || '';
        } else if (resolved.url) {
          anchor.href = resolved.url;
          anchor.target = '_blank';
        }
      } else if (href.startsWith('#')) {
        anchor.href = documentHref(doc.id, href.slice(1));
        anchor.dataset['document'] = doc.id;
        anchor.dataset['section'] = href.slice(1);
      } else if (/^https?:/i.test(href)) {
        anchor.target = '_blank';
      } else if (!/^(mailto:|tel:)/i.test(href)) {
        anchor.removeAttribute('href');
        anchor.classList.add('broken-link');
        anchor.title = 'Referência não encontrada nos documentos de origem';
      }
      anchor.rel = 'noopener noreferrer';
    });
  }

  private rewriteImages(root: HTMLElement): void {
    root.querySelectorAll<HTMLImageElement>('img').forEach((image) => {
      const resolved = this.links().find((link) => this.canonicalHref(link.href) === this.canonicalHref(image.getAttribute('src') || ''));
      if (resolved?.status === 'resolved' && resolved.url) image.src = resolved.url;
      else image.removeAttribute('src');
      image.loading = 'lazy';
    });
  }

  private async renderDiagrams(root: HTMLElement, revision: number): Promise<void> {
    const diagrams = [...root.querySelectorAll<HTMLElement>('pre > code.language-mermaid')];
    if (!diagrams.length) return;
    try {
      const { default: mermaid } = await import('mermaid');
      mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: 'neutral', suppressErrorRendering: true, htmlLabels: false, flowchart: { htmlLabels: false } });
      for (const [index, code] of diagrams.entries()) {
        if (this.destroyed || revision !== this.revision) return;
        try {
          const { svg } = await mermaid.render(`wiki-diagram-${revision}-${index}`, code.textContent || '');
          if (this.destroyed || revision !== this.revision) return;
          const figure = document.createElement('figure');
          figure.className = 'mermaid-diagram';
          figure.setAttribute('aria-label', 'Diagrama do documento');
          figure.innerHTML = DOMPurify.sanitize(svg, { USE_PROFILES: { svg: true, svgFilters: true } });
          code.parentElement?.replaceWith(figure);
        } catch {
          this.diagramWarning.set(true);
        }
      }
      this.scrollToSection(root);
    } catch {
      this.diagramWarning.set(true);
    }
  }

  private scrollToSection(root: HTMLElement): void {
    const heading = this.section();
    if (!heading) return;
    let decoded = heading;
    try { decoded = decodeURIComponent(heading); } catch { /* Preserve malformed legacy fragments. */ }
    const lines = /^L(\d+)(?:-L?\d+)?$/i.exec(decoded);
    if (lines) decoded = `L${lines[1]}`;
    const normalized = normalizeSearch(decoded).match(/[\p{L}\p{N}]+/gu)?.join('-') || '';
    [...root.querySelectorAll<HTMLElement>('[id]')].find((element) => element.id === decoded || element.id === normalized)
      ?.scrollIntoView?.({ block: 'start' });
  }

  private canonicalHref(href: string): string {
    try { return decodeURI(href).normalize('NFC'); }
    catch { return href; }
  }
}