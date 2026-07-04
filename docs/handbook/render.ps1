$ErrorActionPreference = 'Continue'
$log = 'D:\BackupSathish\ma-turf-park\docs\handbook\render.log'
$out = 'D:\BackupSathish\ma-turf-park\docs\MA_Turf_Park_Master_Developer_Handbook.pdf'
$html = 'file:///D:/BackupSathish/ma-turf-park/docs/handbook/master-handbook.html'
$chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
$prof = Join-Path $env:TEMP ('chrome-pdf-' + [guid]::NewGuid().ToString('N'))

"START $(Get-Date -Format o)" | Out-File $log

# stop any stray headless chrome using our temp dirs (leave user's chrome alone by not touching normal ones is hard; we just use isolated profile)
if (Test-Path $out) { Remove-Item $out -Force }

$args = @(
  '--headless=new','--disable-gpu','--no-sandbox',
  "--user-data-dir=$prof",
  '--run-all-compositor-stages-before-draw',
  '--virtual-time-budget=45000',
  '--no-pdf-header-footer',
  "--print-to-pdf=$out",
  $html
)

$p = Start-Process -FilePath $chrome -ArgumentList $args -PassThru -Wait -RedirectStandardError "$log.err" -RedirectStandardOutput "$log.stdout"
"EXITCODE $($p.ExitCode)" | Out-File $log -Append

Start-Sleep -Seconds 2
Remove-Item -Recurse -Force $prof -ErrorAction SilentlyContinue

if (Test-Path $out) {
  $b = [System.IO.File]::ReadAllBytes($out)
  $t = [System.Text.Encoding]::ASCII.GetString($b)
  $pages = ([regex]::Matches($t, '/Type\s*/Page[^s]')).Count
  $kb = [math]::Round($b.Length/1KB, 1)
  $img = $t -match '/XObject'
  "RESULT OK pages=$pages kb=$kb images=$img header=$($t.Substring(0,8))" | Out-File $log -Append
} else {
  "RESULT NOTCREATED" | Out-File $log -Append
}
"END $(Get-Date -Format o)" | Out-File $log -Append
