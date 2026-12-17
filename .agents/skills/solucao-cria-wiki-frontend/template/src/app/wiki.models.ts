export interface WikiHeading {
  id: string;
  text: string;
  level: number;
}

export interface WikiDocument {
  id: string;
  title: string;
  module: string;
  category: string;
  excerpt: string;
  searchText: string;
  assetUrl: string;
  extension: string;
  headings: WikiHeading[];
  modifiedAt: string;
}

export interface WikiCatalog {
  generatedAt: string;
  documents: WikiDocument[];
  modules: { name: string; count: number }[];
  assets: { path: string; url: string }[];
}

export interface WikiLink {
  source: string;
  href: string;
  status: 'resolved' | 'broken';
  target?: string;
  fragment?: string;
  url?: string;
}

export interface WikiLinkReport {
  summary: { total: number; resolved: number; broken: number };
  links: WikiLink[];
}

export const normalizeSearch = (text: string) =>
  text.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

export function documentHref(id: string, heading = ''): string {
  const section = heading ? `&section=${encodeURIComponent(heading)}` : '';
  return `#doc=${encodeURIComponent(id)}${section}`;
}