#!/usr/bin/env sh
# Atalho para macOS e Linux: repassa todos os argumentos para new-wiki-frontend.mjs.
# Exemplo:
#   ./new-wiki-frontend.sh --wiki-name XPTO-wiki-frontend --system-name XPTO \
#     --destination ~/dev/XPTO-wiki-frontend --portal-title XPTO --organization ORG \
#     --menu-group Clientes --menu-subgroup Cadastro
set -eu

if ! command -v node >/dev/null 2>&1; then
  echo "Erro: Node.js nao encontrado. Instale o Node 22.6 ou superior (ex.: brew install node, ou nvm install 22)." >&2
  exit 1
fi

major=$(node -p 'process.versions.node.split(".")[0]')
minor=$(node -p 'process.versions.node.split(".")[1]')
if [ "$major" -lt 22 ] || { [ "$major" -eq 22 ] && [ "$minor" -lt 6 ]; }; then
  echo "Aviso: Node $(node -v) detectado. A wiki gerada exige Node 22.6+ (indexador com --experimental-strip-types)." >&2
fi

script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
exec node "$script_dir/new-wiki-frontend.mjs" "$@"
