<#
.SYNOPSIS
  Switches the issuer DID document served at /.well-known/did.json between Certify's own output
  (as-issued, default) and a conformant copy whose assertionMethod and authentication list the
  verification-method ids (conformant). Used to separate the D-07 effect from the CSL effect in P3.

.DESCRIPTION
  Called by stack.ps1 did-conformant / did-as-issued with -Mode. Conformant mode reads the live document
  from Certify (localhost:8090), rewrites the two relationships, writes nginx\static\did.json, saves both
  versions under evidence\, switches nginx\did-mode\active.conf and recreates certify-nginx.
  Certify code and data are not changed.
#>
param([ValidateSet("conformant", "as-issued")][string]$Mode = "as-issued")
. "$PSScriptRoot\common.ps1"

$modeDir = Join-Path $StackDir "nginx\did-mode"
if ($Mode -eq "conformant") {
  Write-Section "Building conformant DID document from Certify's live one"
  try { $doc = Invoke-RestMethod -Uri "http://localhost:8090/v1/certify/.well-known/did.json" -TimeoutSec 20 }
  catch { Write-Fail "Certify did.json not reachable on localhost:8090 ($($_.Exception.Message))"; exit 1 }
  $ids = @($doc.verificationMethod | ForEach-Object { $_.id })
  if ($ids.Count -eq 0) { Write-Fail "No verificationMethod in Certify's DID document"; exit 1 }
  $before = $doc | ConvertTo-Json -Depth 20
  $doc.assertionMethod = $ids
  $doc.authentication = $ids
  $after = $doc | ConvertTo-Json -Depth 20
  # UTF-8 without byte-order mark: some JSON parsers reject a BOM.
  $utf8 = New-Object System.Text.UTF8Encoding($false)
  [IO.File]::WriteAllText((Join-Path $StackDir "nginx\static\did.json"), $after, $utf8)
  $ev = Join-Path $RepoRoot ("evidence\{0}-did-conformant" -f (Get-Date -Format "yyyy-MM-dd-HHmm"))
  New-Item -ItemType Directory -Force -Path $ev | Out-Null
  [IO.File]::WriteAllText((Join-Path $ev "did-as-issued.json"), $before, $utf8)
  [IO.File]::WriteAllText((Join-Path $ev "did-conformant.json"), $after, $utf8)
  Write-Ok ("assertionMethod and authentication now list: " + ($ids -join ", "))
  Write-Host "  saved both versions to $ev"
}
Copy-Item (Join-Path $modeDir "$Mode.conf") (Join-Path $modeDir "active.conf") -Force

Write-Section "Recreating certify-nginx"
docker compose up -d --force-recreate certify-nginx | Out-Null
if (-not (Wait-ForUrl "http://localhost:8091/.well-known/did.json" 60)) { Write-Fail "did.json not served after switch"; exit 1 }
$r = Invoke-WebRequest -Uri "http://localhost:8091/.well-known/did.json" -UseBasicParsing -TimeoutSec 20
$served = $r.Headers["X-DID-Mode"]
$am = ($r.Content | ConvertFrom-Json).assertionMethod -join ", "
if ($served -eq $Mode) { Write-Ok "DID mode: $served; assertionMethod = $am" } else { Write-Fail "Expected mode $Mode, nginx reports '$served'" }
Write-Note "Public document follows within seconds through the tunnel. Check with the offline verifier or a browser."
