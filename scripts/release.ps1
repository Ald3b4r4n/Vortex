<#
.SYNOPSIS
  Publica os pacotes de dist\ como release no GitHub (requer gh autenticado).
  Rode .\scripts\build.ps1 antes.
#>
param(
    [string]$Version,
    [string]$Notes = ''
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
if (-not $Version) {
    $Version = (Select-String -Path gradle.properties -Pattern '^vortex\.version=(.+)$').Matches[0].Groups[1].Value.Trim()
}
$files = Get-ChildItem dist -File | ForEach-Object { $_.FullName }
if (-not $files) { throw 'dist\ está vazio: rode .\scripts\build.ps1 primeiro.' }
$tag = "v$Version"
if (-not $Notes) { $Notes = "Vortex $Version para Android e Windows." }
gh release create $tag @files --title "Vortex $Version" --notes $Notes --latest
