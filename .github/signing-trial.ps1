$ErrorActionPreference = 'Continue'
$d = $env:DIST
function Note($t) { Write-Output "::notice title=$d::$t" }
$app = Resolve-Path 'target/jpackage/EVM Tracker'
$exe = Join-Path $app 'EVM Tracker.exe'
$ver = (Select-String -Path "$app/runtime/release" -Pattern '^(JAVA_RUNTIME_VERSION|IMPLEMENTOR)=').Line -join ' '
Note $ver
$pe = Get-ChildItem $app -Recurse -File | Where-Object { $_.Extension -in '.exe', '.dll' }
$sig = $pe | ForEach-Object { $s = Get-AuthenticodeSignature $_.FullName; [pscustomobject]@{ N = $_.Name; S = "$($s.Status)"; C = ($s.SignerCertificate.Subject -replace '^CN="?([^,"]+).*', '$1') } }
Note ("BEFORE total=$($pe.Count) " + (($sig | Group-Object S, C | ForEach-Object { "[$($_.Count) $($_.Name)]" }) -join ' '))
Note ("NOT VALID: " + (($sig | Where-Object S -ne 'Valid').N -join ', '))
$i = Get-Item $exe
$b = [IO.File]::ReadAllBytes($exe); $h = [BitConverter]::ToInt32($b, 0x3c); $dir = $h + 24 + 112 + 32
Note ("LAUNCHER readonly=$($i.IsReadOnly) size=$($b.Length) certOffset=$([BitConverter]::ToUInt32($b,$dir)) certSize=$([BitConverter]::ToUInt32($b,$dir+4))")
$c = New-SelfSignedCertificate -Type CodeSigningCert -Subject 'CN=EVM signing trial (throwaway)' -CertStoreLocation Cert:\CurrentUser\My
Export-Certificate $c -FilePath "$env:RUNNER_TEMP/t.cer" | Out-Null
Import-Certificate "$env:RUNNER_TEMP/t.cer" -CertStoreLocation Cert:\LocalMachine\Root | Out-Null
$st = (Get-ChildItem 'C:\Program Files (x86)\Windows Kits\10\bin\*\x64\signtool.exe' | Sort-Object FullName | Select-Object -Last 1).FullName
function Sign($label) {
  $o = & $st sign /fd SHA256 /sha1 $c.Thumbprint /tr http://timestamp.digicert.com /td SHA256 $exe 2>&1 | Out-String
  $code = $LASTEXITCODE
  $s = Get-AuthenticodeSignature $exe
  Note "$label exit=$code status=$($s.Status) signer=$($s.SignerCertificate.Subject) timestamped=$($null -ne $s.TimeStamperCertificate) :: $(($o -replace '\s+', ' ').Trim())"
  return
}
Sign 'SIGN AS BUILT'
$i.IsReadOnly = $false
Sign 'SIGN AFTER CLEARING READ-ONLY'
if ((Get-AuthenticodeSignature $exe).Status -ne 'Valid') {
  $b = [IO.File]::ReadAllBytes($exe); for ($k = 0; $k -lt 8; $k++) { $b[$dir + $k] = 0 }; [IO.File]::WriteAllBytes($exe, $b)
  Sign 'SIGN AFTER CLEARING STALE HEADER'
}
$p = Start-Process $exe -PassThru; Start-Sleep 15; $p.Refresh()
$w = Get-Process | Where-Object { $_.MainWindowTitle } | ForEach-Object { "$($_.ProcessName): $($_.MainWindowTitle)" }
Note "RUN alive=$(-not $p.HasExited) windows=$($w -join ' | ')"
Get-Process 'EVM Tracker' -ErrorAction SilentlyContinue | Stop-Process -Force
exit 0
