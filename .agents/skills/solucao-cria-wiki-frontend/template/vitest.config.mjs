import { fileURLToPath } from 'node:url';
import angular from '@analogjs/vite-plugin-angular';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [angular({ tsconfig: fileURLToPath(new URL('./tsconfig.spec.json', import.meta.url)) })],
  test: {
    globals: true,
    environment: 'jsdom',
    include: ['src/**/*.spec.ts', 'scripts/**/*.spec.ts'],
    setupFiles: ['src/test-setup.ts'],
    // Worker threads avoid child-process IPC startup failures on the Windows host.
    pool: 'threads',
    maxWorkers: 1,
    reporters: ['default', ['vitest-sonar-reporter', { outputFile: 'reports/sonar-report.xml' }]],
    coverage: {
      enabled: true,
      provider: 'v8',
      reportsDirectory: 'coverage',
      reporter: ['html', 'lcovonly', 'text-summary'],
      include: ['src/**/*.ts', 'scripts/**/*.ts'],
      exclude: ['src/**/*.spec.ts', 'scripts/**/*.spec.ts', 'src/test-setup.ts'],
      thresholds: { lines: 80, statements: 80, functions: 80, branches: 80 },
    },
  },
});