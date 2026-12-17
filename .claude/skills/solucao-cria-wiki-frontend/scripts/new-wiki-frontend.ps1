<#
.SYNOPSIS
  Cria um portal "wiki frontend" (Angular 19 + Vitest) a partir do template da skill solucao-cria-wiki-frontend.

.DESCRIPTION
  Cria a pasta <Destination> (caminho completo do projeto) a partir de template/, substitui os tokens __PROJECT_NAME__,
  __PORTAL_TITLE__ e __DEV_PORT__ e gera wiki.config.json com aplicacoes, camadas e rotulos do menu.
  Nome do sistema, organizacao, grupo/subgrupo do menu, titulo do portal e pasta do projeto
  sao obrigatorios e informados pelo usuario. Sem -Applications, usa o SystemName.
  Sem -PackageName, usa o WikiName em minusculas.
  Para macOS e Linux, use new-wiki-frontend.sh (ou new-wiki-frontend.mjs), com os mesmos parametros.
  NAO cria nem copia pastas de documentacao (_<id>_sdd): elas sao incluidas depois pelo usuario.
  Aborta, sem gravar nada, se algum arquivo do template ja existir no destino.

.EXAMPLE
  .\new-wiki-frontend.ps1 -WikiName XPTO-wiki-frontend -SystemName XPTO -Destination C:\dev\XPTO-wiki-frontend `
    -PackageName xpto-wiki-frontend -PortalTitle XPTO -Organization ORG -MenuGroup Grupo -MenuSubgroup Subgrupo

.EXAMPLE
  .\new-wiki-frontend.ps1 -WikiName XPTO-wiki-frontend -SystemName XPTO -Destination C:\dev\XPTO-wiki-frontend `
    -PackageName xpto-wiki-frontend -PortalTitle XPTO -Organization ORG -MenuGroup Clientes -MenuSubgroup Cadastro `
    -Applications 'XPTO','XPTO Mobile=_xpto_mobile_sdd' -Port 4202
#>
[CmdletBinding()]
param(
  # Nome da wiki (ex.: XPTO-wiki-frontend). Padrao do -PackageName, em minusculas.
  [Parameter(Mandatory = $true)][string]$WikiName,
  # Nome do sistema documentado (substitui o exemplo XPTO). Informado pelo usuario.
  [Parameter(Mandatory = $true)][string]$SystemName,
  # Pasta completa do projeto a ser criada (ex.: C:\dev\XPTO-wiki-frontend). Usada como esta, sem anexar o WikiName.
  [Parameter(Mandatory = $true)][string]$Destination,
  # Pacote npm / projeto Angular. Opcional: padrao = WikiName em minusculas.
  [string]$PackageName,
  [Parameter(Mandatory = $true)][string]$PortalTitle,
  # Itens "ROTULO" ou "ROTULO=pasta". Sem pasta, usa _<id>_sdd. O id e o rotulo em minusculas sem espacos/acentos.
  [string[]]$Applications,
  [Parameter(Mandatory = $true)][string]$Organization,
  [string]$Subtitle = 'Base de Conhecimento',
  [string]$BrandMark,
  [Parameter(Mandatory = $true)][string]$MenuGroup,
  [Parameter(Mandatory = $true)][string]$MenuSubgroup,
  # Itens "id=Rotulo", na ordem do menu. A primeira e a camada padrao.
  [string[]]$Layers = @('legado=Sistema legado', 'frontend=Frontend', 'backend=Backend'),
  [ValidateRange(1024, 65535)][int]$Port = 4201
)

$ErrorActionPreference = 'Stop'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$template = Join-Path (Split-Path -Parent $PSScriptRoot) 'template'
if (-not (Test-Path -LiteralPath $template -PathType Container)) { throw "Template nao encontrado: $template" }

function ConvertTo-Slug([string]$value) {
  $normalized = $value.Normalize([Text.NormalizationForm]::FormD)
  $ascii = -join ($normalized.ToCharArray() | Where-Object { [Globalization.CharUnicodeInfo]::GetUnicodeCategory($_) -ne 'NonSpacingMark' })
  return (($ascii.ToLowerInvariant() -replace '[^a-z0-9]+', '-') -replace '^-+|-+$', '')
}

function ConvertTo-JsonText([string]$value) {
  $builder = New-Object System.Text.StringBuilder
  foreach ($char in $value.ToCharArray()) {
    switch ($char) {
      '"' { [void]$builder.Append('\"') }
      '\' { [void]$builder.Append('\\') }
      default {
        if ([int]$char -lt 0x20) { [void]$builder.AppendFormat('\u{0:x4}', [int]$char) } else { [void]$builder.Append($char) }
      }
    }
  }
  return '"' + $builder.ToString() + '"'
}

$WikiName = $WikiName.Trim()
if ($WikiName -notmatch '^[A-Za-z0-9][A-Za-z0-9-]*$') { throw "WikiName invalido: '$WikiName' (use letras sem acento, numeros e hifen; ex.: XPTO-wiki-frontend)." }
if (-not $PackageName -or -not $PackageName.Trim()) { $PackageName = $WikiName.ToLowerInvariant() }
$ProjectName = $PackageName.Trim()
if ($ProjectName -notmatch '^[a-z0-9][a-z0-9._-]*$') { throw "PackageName invalido: '$ProjectName' (use minusculas, numeros, ponto, hifen)." }
foreach ($pair in @{ SystemName = $SystemName; PortalTitle = $PortalTitle; Organization = $Organization; MenuGroup = $MenuGroup; MenuSubgroup = $MenuSubgroup }.GetEnumerator()) {
  if (-not $pair.Value -or -not $pair.Value.Trim()) { throw "$($pair.Key) nao pode ser vazio." }
}
$Destination = [IO.Path]::GetFullPath($Destination)
if (-not $Applications) { $Applications = @($SystemName.Trim()) }
if (-not $BrandMark) { $BrandMark = $PortalTitle.Trim().Substring(0, 1).ToUpperInvariant() }

$apps = @()
foreach ($item in $Applications) {
  $parts = $item.Split('=', 2)
  $label = $parts[0].Trim()
  $id = ConvertTo-Slug $label
  if (-not $id) { throw "Aplicacao invalida: '$item'." }
  $source = if ($parts.Count -gt 1 -and $parts[1].Trim()) { $parts[1].Trim() } else { '_' + ($id -replace '-', '_') + '_sdd' }
  if ($source -notmatch '^[\w.-]+$' -or $source -eq '..' -or $source -eq '.') { throw "Pasta de documentacao invalida para '$label': '$source' (use nome simples, sem caminho)." }
  $base = if ($apps.Count -eq 0) { '' } else { "$id/" }
  $apps += [pscustomobject]@{ id = $id; label = $label; source = $source; base = $base }
}
if ($apps.Count -eq 0) { throw 'Informe ao menos uma aplicacao.' }
$duplicated = $apps | Group-Object id | Where-Object Count -gt 1
if ($duplicated) { throw "Ids de aplicacao duplicados: $(($duplicated | ForEach-Object Name) -join ', ')" }
$reserved = $apps | Where-Object { $_.base -and ($Layers | ForEach-Object { $_.Split('=')[0].Trim() }) -contains $_.id }
if ($reserved) { throw "Id de aplicacao conflita com id de camada: $(($reserved | ForEach-Object id) -join ', ')" }

$layerItems = @()
foreach ($item in $Layers) {
  $parts = $item.Split('=', 2)
  $id = $parts[0].Trim()
  if ($id -notmatch '^[a-z0-9][a-z0-9-]*$' -or $parts.Count -lt 2 -or -not $parts[1].Trim()) { throw "Camada invalida: '$item' (formato id=Rotulo)." }
  $layerItems += [pscustomobject]@{ id = $id; label = $parts[1].Trim() }
}

# Artefatos locais do template (testes/instalação na fonte) nunca vão para a wiki gerada.
$skipDirs = @('node_modules', 'coverage', 'reports', 'dist', '.angular')
$skipFiles = @('.npmignore')
# O npm descarta arquivos .gitignore ao publicar; por isso o template o traz como "gitignore".
function Get-TargetRelative([string]$relative) {
  if ($relative -eq 'gitignore') { return '.gitignore' }
  return $relative
}
$files = Get-ChildItem -LiteralPath $template -Recurse -File -Force | Where-Object {
  $relative = $_.FullName.Substring($template.Length + 1)
  $first = ($relative -split '[\\/]')[0]
  -not ($skipDirs -contains $first) -and -not ($relative -eq '.gitignore') -and -not ($skipFiles -contains $relative)
}
$collisions = $files | ForEach-Object { Join-Path $Destination (Get-TargetRelative $_.FullName.Substring($template.Length + 1)) } | Where-Object { Test-Path -LiteralPath $_ }
if (Test-Path -LiteralPath (Join-Path $Destination 'wiki.config.json')) { $collisions = @($collisions) + (Join-Path $Destination 'wiki.config.json') }
if ($collisions) { throw "Destino ja contem arquivos do template; nada foi gravado:`n  $(@($collisions) -join "`n  ")" }

$tokens = [ordered]@{ '__PROJECT_NAME__' = $ProjectName; '__PORTAL_TITLE__' = $PortalTitle.Trim(); '__DEV_PORT__' = [string]$Port }
$binaryExtensions = @('.ico', '.png', '.jpg', '.jpeg', '.gif', '.webp', '.woff', '.woff2')
foreach ($file in $files) {
  $target = Join-Path $Destination (Get-TargetRelative $file.FullName.Substring($template.Length + 1))
  [void](New-Item -ItemType Directory -Force -Path (Split-Path -Parent $target))
  if ($binaryExtensions -contains $file.Extension.ToLowerInvariant()) {
    Copy-Item -LiteralPath $file.FullName -Destination $target
    continue
  }
  $text = [IO.File]::ReadAllText($file.FullName, $utf8)
  foreach ($key in $tokens.Keys) { $text = $text.Replace($key, $tokens[$key]) }
  [IO.File]::WriteAllText($target, $text, $utf8)
}

$appJson = ($apps | ForEach-Object {
    "    { `"id`": $(ConvertTo-JsonText $_.id), `"label`": $(ConvertTo-JsonText $_.label), `"source`": $(ConvertTo-JsonText $_.source), `"base`": $(ConvertTo-JsonText $_.base) }"
  }) -join ",`n"
$layerJson = ($layerItems | ForEach-Object { "    { `"id`": $(ConvertTo-JsonText $_.id), `"label`": $(ConvertTo-JsonText $_.label) }" }) -join ",`n"
$config = @"
{
  "portalTitle": $(ConvertTo-JsonText $PortalTitle.Trim()),
  "organization": $(ConvertTo-JsonText $Organization),
  "subtitle": $(ConvertTo-JsonText $Subtitle),
  "brandMark": $(ConvertTo-JsonText $BrandMark),
  "menu": { "group": $(ConvertTo-JsonText $MenuGroup), "subgroup": $(ConvertTo-JsonText $MenuSubgroup) },
  "applications": [
$appJson
  ],
  "layers": [
$layerJson
  ]
}
"@
[IO.File]::WriteAllText((Join-Path $Destination 'wiki.config.json'), ($config -replace "`r`n", "`n") + "`n", $utf8)

Write-Output "Portal criado em $Destination ($($files.Count + 1) arquivos)."
Write-Output "Projeto: $ProjectName | Porta: $Port"
foreach ($app in $apps) { Write-Output ("  {0} -> {1}/{{{2}}} -> public/{3}<camada>" -f $app.label, $app.source, (($layerItems | ForEach-Object id) -join ','), $app.base) }
Write-Output 'Pastas de documentacao NAO foram criadas: inclua-as e execute npm run index:content.'