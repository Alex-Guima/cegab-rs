import { InjectionToken } from '@angular/core';
import settings from '../../wiki.config.json';

export interface WikiApplication {
  id: string;
  label: string;
  source: string;
  base: string;
}

export interface WikiLayer {
  id: string;
  label: string;
}

export interface WikiConfig {
  portalTitle: string;
  organization: string;
  subtitle: string;
  brandMark: string;
  menu: { group: string; subgroup: string };
  applications: WikiApplication[];
  layers: WikiLayer[];
}

export const WIKI_CONFIG = new InjectionToken<WikiConfig>('WIKI_CONFIG', {
  providedIn: 'root',
  factory: () => settings as WikiConfig,
});
