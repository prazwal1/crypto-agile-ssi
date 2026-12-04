<#
.SYNOPSIS
  Single entry point for operating the local Inji stack.

.DESCRIPTION
  Runs one of the scripts in .\scripts and records the full console output in
  logs\<timestamp>-<command>.log so every run is traceable.

.EXAMPLE
  .\stack.ps1 start            # pull images, start containers, publish tunnels, check health
  .\stack.ps1 refresh-tunnels  # replace dead quick tunnels, update issuer URL and DID
  .\stack.ps1 check            # local and public health checks
  .\stack.ps1 restart-issuer   # restart Certify and nginx after a config change
  .\stack.ps1 apply-patches    # apply sql\patches\*.sql to the running database
  .\stack.ps1 issue-offer      # create a pre-authorized test credential offer (QR in offer.html)
  .\stack.ps1 capture-baseline # save issuer DID and metadata to evidence\<date>-issuer-baseline
  .\stack.ps1 reset-keys       # regenerate issuer keys (invalidates issued credentials)
  .\stack.ps1 diagnose-verifier # layer test, logs and config of Inji Verify into evidence\
  .\stack.ps1 add-credential-config # register config\credential-configs\FarmerCredentialSdJwt.json in Certify (D-02)
  .\stack.ps1 diagnose-certify-auth # which request triggers Certify's InsufficientAuthenticationException
  .\stack.ps1 export-presentation # latest stored VP submissions (photo redacted) into evidence\
  .\stack.ps1 did-conformant      # serve a DID document with key ids in assertionMethod (D-03/D-07 test condition)
  .\stack.ps1 did-as-issued       # back to Certify's own DID document (default)
  .\stack.ps1 stop             # stop containers, keep data
#>
param(
  [Parameter(Position = 0)]
  [ValidateSet("start", "refresh-tunnels", "check", "restart-issuer", "apply-patches", "issue-offer", "capture-baseline", "reset-keys", "diagnose-verifier", "export-presentation", "add-credential-config", "diagnose-certify-auth", "did-conformant", "did-as-issued", "stop")]
  [string]$Command = "check"
)

$map = @{
  "start"            = "start-stack.ps1"
  "refresh-tunnels"  = "refresh-tunnels.ps1"
  "check"            = "check-health.ps1"
  "restart-issuer"   = "restart-issuer.ps1"
  "apply-patches"    = "apply-sql-patches.ps1"
  "issue-offer"      = "issue-test-offer.ps1"
  "capture-baseline" = "capture-issuer-baseline.ps1"
  "reset-keys"       = "reset-issuer-keys.ps1"
  "diagnose-verifier" = "diagnose-verifier.ps1"
  "export-presentation" = "export-presentation.ps1"
  "add-credential-config" = "add-credential-config.ps1"
  "diagnose-certify-auth" = "diagnose-certify-auth.ps1"
  "did-conformant"   = "did-mode.ps1"
  "did-as-issued"    = "did-mode.ps1"
  "stop"             = "stop-stack.ps1"
}

Set-Location $PSScriptRoot
New-Item -ItemType Directory -Force -Path .\logs | Out-Null
$log = Join-Path $PSScriptRoot ("logs\{0}-{1}.log" -f (Get-Date -Format "yyyyMMdd-HHmmss"), $Command)
Start-Transcript -Path $log -Force | Out-Null
try {
  if ($Command -like "did-*") { & (Join-Path $PSScriptRoot "scripts\did-mode.ps1") -Mode ($Command -replace '^did-','') }
  else { & (Join-Path $PSScriptRoot "scripts\$($map[$Command])") }
} finally {
  Stop-Transcript | Out-Null
  Write-Host "Log: $log"
}
