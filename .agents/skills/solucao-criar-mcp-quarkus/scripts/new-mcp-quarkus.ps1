<#
.SYNOPSIS
  Cria a estrutura base de um servidor MCP Quarkus a partir do template da skill solucao-criar-mcp-quarkus.

.DESCRIPTION
  Copia template/ para <Destination> e substitui os tokens @@...@@ (pacote, artifactId, versao do Java,
  sigla, sistema consumidor, client OIDC e metadados do catalog-info). Gera somente a estrutura base
  (dto, enums, exception, utils, testes, pom, wrapper Maven, Dockerfiles, catalog-info, README).
  Os pacotes resource/ e tools/ sao criados vazios (apenas package-info.java): as funcionalidades sao
  geradas depois pelo agente a partir das specs, do Swagger e da DDL informados pelo usuario.
  Aborta, sem gravar nada, se o destino ja existir e nao estiver vazio. Um diretorio existente
  e vazio pode ser usado. Nunca mescla nem sobrescreve uma estrutura existente.

.EXAMPLE
  .\new-mcp-quarkus.ps1 -Destination C:\dev\siacx-backend-mcp-server-siabe -Sigla SIABE -Sistema SIACX `
    -BasePackage br.gov.caixa.siabe.mcp -JavaVersion 21 -HttpPort 8080 `
    -OidcAuthServerUrl https://login.example/auth/realms/intranet -OidcClientId cli-ser-abe
#>
[CmdletBinding()]
param(
  # Pasta completa do projeto a ser criada. Usada como informada.
  [Parameter(Mandatory = $true)][string]$Destination,
  # Sigla do sistema cujas APIs serao expostas como tools (ex.: SIICO).
  [Parameter(Mandatory = $true)][string]$Sigla,
  # Sistema consumidor/dono do MCP (ex.: SIACX).
  [Parameter(Mandatory = $true)][string]$Sistema,
  [Parameter(Mandatory = $true)][ValidateSet('17', '21', '25')][string]$JavaVersion,
  # Porta HTTP definida explicitamente pelo usuario.
  [Parameter(Mandatory = $true)][ValidateRange(1, 65535)][int]$HttpPort,
  # URL absoluta do realm OIDC definida explicitamente pelo usuario.
  [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][ValidatePattern('^https?://\S+$')][string]$OidcAuthServerUrl,
  # Client OIDC (Keycloak) usado pelo servidor MCP.
  [Parameter(Mandatory = $true)][string]$OidcClientId,
  # Prefixo das classes/variaveis (ex.: ICO -> IcoMcp...Resource, API_KEY_ICO). Padrao: sigla sem o "SI" inicial.
  [string]$Prefixo,
  # Pacote base Java e groupId Maven: sempre informado pelo usuario, sem valor padrao.
  [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][string]$BasePackage,
  # Padrao: mcp-servidor-<prefixo>
  [string]$ArtifactId,
  # Padrao: <sistema>-backend-mcp-server-<sigla>
  [string]$RepoName,
  [string]$GithubOrg = 'caixagithub',
  [string]$Owner = 'group:default/g_az_box_cxiar',
  [string]$FeedbackEmail = 'cxnde04@corp.caixa.gov.br',
  # Padrao: sonarqube-produtos4/<repo>
  [string]$SonarProjectKey
)

$ErrorActionPreference = 'Stop'
$utf8 = New-Object System.Text.UTF8Encoding($false)
$template = Join-Path (Split-Path -Parent $PSScriptRoot) 'template'
if (-not (Test-Path -LiteralPath $template -PathType Container)) { throw "Template nao encontrado: $template" }

$Sigla = $Sigla.Trim().ToUpperInvariant()
$Sistema = $Sistema.Trim().ToUpperInvariant()
if ($Sigla -notmatch '^[A-Z][A-Z0-9]{1,15}$') { throw "Sigla invalida: '$Sigla' (letras e numeros, ex.: SIICO)." }
if ($Sistema -notmatch '^[A-Z][A-Z0-9]{1,15}$') { throw "Sistema invalido: '$Sistema' (letras e numeros, ex.: SIACX)." }
if (-not $Prefixo) { $Prefixo = if ($Sigla.Length -gt 2 -and $Sigla.StartsWith('SI')) { $Sigla.Substring(2) } else { $Sigla } }
$Prefixo = $Prefixo.Trim().ToUpperInvariant()
if ($Prefixo -notmatch '^[A-Z][A-Z0-9]{1,15}$') { throw "Prefixo invalido: '$Prefixo'." }
$BasePackage = $BasePackage.Trim()
if ($BasePackage -notmatch '^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$') { throw "Pacote invalido: '$BasePackage' (ex.: br.gov.caixa.siico.mcp)." }
if (-not $ArtifactId) { $ArtifactId = "mcp-servidor-$($Prefixo.ToLowerInvariant())" }
if ($ArtifactId -notmatch '^[a-z][a-z0-9.-]*$') { throw "ArtifactId invalido: '$ArtifactId'." }
if (-not $RepoName) { $RepoName = "$($Sistema.ToLowerInvariant())-backend-mcp-server-$($Sigla.ToLowerInvariant())" }
if ($RepoName -notmatch '^[a-z0-9][a-z0-9._-]*$') { throw "RepoName invalido: '$RepoName'." }
if (-not $SonarProjectKey) { $SonarProjectKey = "sonarqube-produtos4/$RepoName" }
if ($OidcClientId -notmatch '^[A-Za-z0-9._-]+$') { throw "OidcClientId invalido: '$OidcClientId'." }
$Destination = [IO.Path]::GetFullPath($Destination)

# Preflight antes de montar ou gravar arquivos: nunca mescla com destino existente.
if (Test-Path -LiteralPath $Destination) {
  if (-not (Test-Path -LiteralPath $Destination -PathType Container)) {
    throw "O destino ja existe e nao e uma pasta; nada foi criado: $Destination"
  }

  $existingItems = Get-ChildItem -LiteralPath $Destination -Force | Select-Object -First 1
  if ($existingItems) {
    $structureMarkers = @('pom.xml', 'src', '.mvn', 'mvnw', 'mvnw.cmd', 'catalog-info.yaml')
    $existingStructure = $structureMarkers | Where-Object {
      Test-Path -LiteralPath (Join-Path $Destination $_)
    }
    if ($existingStructure) {
      throw "Ja existe uma estrutura MCP no destino ($($existingStructure -join ', ')); nenhuma alteracao foi feita: $Destination"
    }
    throw "O destino nao esta vazio; por seguranca, nada foi criado: $Destination"
  }
}

$packageDir = $BasePackage.Replace('.', '\')
$tokens = [ordered]@{
  '@@BASE_PACKAGE@@'      = $BasePackage
  '@@PACKAGE_PATH@@'      = $BasePackage.Replace('.', '/')
  '@@ARTIFACT_ID@@'       = $ArtifactId
  '@@JAVA_VERSION@@'      = $JavaVersion
  '@@HTTP_PORT@@'         = [string]$HttpPort
  '@@REPO_NAME@@'         = $RepoName
  '@@SIGLA@@'             = $Sigla
  '@@SISTEMA@@'           = $Sistema
  '@@PREFIXO_UPPER@@'     = $Prefixo
  '@@OIDC_AUTH_SERVER_URL@@' = $OidcAuthServerUrl.Trim()
  '@@OIDC_CLIENT_ID@@'    = $OidcClientId.Trim()
  '@@GITHUB_ORG@@'        = $GithubOrg.Trim()
  '@@OWNER@@'             = $Owner.Trim()
  '@@FEEDBACK_EMAIL@@'    = $FeedbackEmail.Trim()
  '@@SONAR_PROJECT_KEY@@' = $SonarProjectKey.Trim()
}
$verbatim = @('mvnw', 'mvnw.cmd')

# Monta tudo em memoria antes de gravar: nenhum arquivo e escrito se houver colisao ou token pendente.
$plan = @()
foreach ($file in Get-ChildItem -LiteralPath $template -Recurse -File -Force) {
  $relative = $file.FullName.Substring($template.Length + 1).Replace('@@PACKAGE_DIR@@', $packageDir).Replace('@@ARTIFACT_ID@@', $ArtifactId)
  $target = Join-Path $Destination $relative
  if ($verbatim -contains $file.Name -or $file.Extension -in @('.jar', '.crt')) {
    $plan += [pscustomobject]@{ Source = $file.FullName; Target = $target; Text = $null }
    continue
  }
  $text = [IO.File]::ReadAllText($file.FullName, $utf8)
  foreach ($key in $tokens.Keys) { $text = $text.Replace($key, $tokens[$key]) }
  if ($text.Contains('@@')) { throw "Token nao substituido em $relative" }
  $plan += [pscustomobject]@{ Source = $file.FullName; Target = $target; Text = $text }
}

$collisions = $plan | Where-Object { Test-Path -LiteralPath $_.Target } | ForEach-Object Target
if ($collisions) { throw "Destino ja contem arquivos do template; nada foi gravado:`n  $(@($collisions) -join "`n  ")" }

foreach ($item in $plan) {
  [void](New-Item -ItemType Directory -Force -Path (Split-Path -Parent $item.Target))
  if ($null -eq $item.Text) { Copy-Item -LiteralPath $item.Source -Destination $item.Target }
  else { [IO.File]::WriteAllText($item.Target, $item.Text, $utf8) }
}

$pascal = $Prefixo.Substring(0, 1) + $Prefixo.Substring(1).ToLowerInvariant()
Write-Output "Estrutura MCP criada em $Destination ($($plan.Count) arquivos)."
Write-Output "Pacote: $BasePackage | ArtifactId: $ArtifactId | Java: $JavaVersion | Repo: $RepoName"
Write-Output "Classes futuras: ${pascal}Mcp<Dominio>Resource / Mcp${pascal}<Dominio>Tools | Env: URL_APIM, API_KEY_${Prefixo}, OIDC_CLIENT_SECRET"
Write-Output 'Pacotes resource/ e tools/ criados sem funcionalidade (somente package-info.java).'
