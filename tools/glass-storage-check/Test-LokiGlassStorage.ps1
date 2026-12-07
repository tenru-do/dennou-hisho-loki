$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Get-LokiGlassStorage.ps1')

function Assert-True {
    param([bool]$Condition, [string]$Description)
    if (!$Condition) { throw ('FAIL: ' + $Description) }
    $script:checks++
}

function Assert-Rejected {
    param([scriptblock]$Action, [string]$Description)
    $rejected = $false
    try { $null = & $Action }
    catch { $rejected = $true }
    Assert-True $rejected $Description
}

$checks = 0
$records = @'
device {
  serial: "fixture_usb_phone"
  state: DEVICE
  model: "SM_S942Q"
  connection_type: USB
  transport_id: 2
}
device {
  serial: "fixture_usb_glass"
  state: DEVICE
  model: "RG_glasses"
  connection_type: USB
  transport_id: 7
}
device {
  serial: "192.0.2.1:5555"
  state: DEVICE
  model: "RG_glasses"
  connection_type: SOCKET
  transport_id: 9
}
'@
$glass = Select-StorageGlass $records
Assert-True ($glass.Serial -eq 'fixture_usb_glass' -and $glass.Transport -eq '7') 'unique USB glasses selected alongside phone and socket glasses'
Assert-Rejected { Select-StorageGlass '' } 'empty USB inventory rejected'
Assert-Rejected { Select-StorageGlass ($records.Replace('state: DEVICE', 'state: UNAUTHORIZED')) } 'unauthorized devices rejected'
Assert-Rejected { Select-StorageGlass ($records + "`r`n" + $records.Replace('fixture_usb_glass','fixture_usb_glass_other').Replace('transport_id: 7','transport_id: 11')) } 'multiple USB glasses rejected'
Assert-Rejected { Select-StorageGlass ($records.Replace('connection_type: USB','connection_type: SOCKET')) } 'non-USB inventory rejected'

$payload = @'
model=RG-glasses
cnss=stopped
logcatd=running
cnssPid=
logcatdPid=4123
boot=01234567-89ab-cdef-0123-456789abcdef
Filesystem      1K-blocks     Used Available Use% Mounted on
/dev/block/dm-18 19707756 16857636 2719048 87% /storage/emulated/0/Android/obb
'@
$data = Convert-StorageSnapshot $payload
Assert-True ($data.FreeKiB -eq 2719048) 'reported Available column read'
Assert-True ($data.TotalKiB -eq 19707756) 'reported 1K-blocks column read'
Assert-True ($data.Cnss -eq 'stopped' -and $data.CnssPid -eq '') 'stopped service ignores PID'
Assert-True ($data.Logcatd -eq 'running' -and $data.LogcatdPid -eq '4123') 'running service and PID read'
Assert-True ($data.Boot -eq '01234567-89ab-cdef-0123-456789abcdef') 'boot identity read'
Assert-Rejected { Convert-StorageSnapshot ($payload.Replace('RG-glasses','SM-S942Q')) } 'device revalidated after transport selection'
Assert-Rejected { Convert-StorageSnapshot 'model=RG-glasses' } 'missing disk result rejected'
Assert-True ((Convert-StorageSnapshot ($payload.Replace('cnss=stopped','cnss='))).Cnss -eq 'unknown') 'missing init property becomes unknown'

Assert-True ((Compare-StorageService 'running' 'stopped' '410' '' 'same' 'same') -like '*停止状態から再開*') 'stopped to running transition detected'
Assert-True ((Compare-StorageService 'running' 'restarting' '410' '' '' '') -like '*再起動処理から復帰*') 'restart transition detected when PID is unavailable'
Assert-True ((Compare-StorageService 'running' 'running' '410' '410' 'new' 'old') -like '*再起動*') 'restart across reused PID detected by boot ID'
Assert-True ((Compare-StorageService 'running' 'running' '410' '409' '' '') -like '*再開を検出*') 'restart detected by changed PID'
Assert-True ((Compare-StorageService 'running' 'running' '' '' '' '') -like '*不明*') 'missing identity does not imply stable service'
Assert-True ((Compare-StorageService 'running' 'running' '410' '410' 'same' 'same') -like '*変化を検出せず*') 'same observations are unchanged'
Assert-True ((Compare-StorageService 'unknown' 'running' '' '' '' '') -like '不明*') 'unknown service state displayed distinctly'

$buffer = [Text.Encoding]::UTF8.GetBytes($records)
$stream = [IO.MemoryStream]::new($buffer)
try {
    $decoded = [Text.Encoding]::UTF8.GetString((Read-StorageFrameBytes $stream $buffer.Length ([Diagnostics.Stopwatch]::StartNew())))
    Assert-True ($decoded -ceq $records) 'exact frame bytes read'
    Assert-Rejected { Read-StorageFrameBytes $stream 4 ([Diagnostics.Stopwatch]::StartNew()) } 'truncated frame rejected'
}
finally { $stream.Dispose() }

$testDirectory = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot ('..\..\.build-glass-storage-check-test-' + [Guid]::NewGuid().ToString('N'))))
$testPath = Get-StorageBaselinePath $testDirectory $glass.Serial
try {
    Assert-True ($null -eq (Read-StorageBaseline $testPath)) 'new device starts without history'
    Assert-True ($testPath -notlike ('*' + $glass.Serial + '*')) 'serial does not appear in baseline filename'
    Assert-True ($testPath -ne (Get-StorageBaselinePath $testDirectory 'another_fixture')) 'devices have separate baseline'
    Save-StorageBaseline $testPath $data
    $previous = Read-StorageBaseline $testPath
    Assert-True ($previous.FreeKiB -eq 2719048) 'baseline persisted'
    $data.FreeKiB -= 1024
    Save-StorageBaseline $testPath $data
    $latest = Read-StorageBaseline $testPath
    Assert-True ($latest.FreeKiB -eq 2718024) 'baseline atomically replaced on next measurement'
    Assert-True (([IO.File]::ReadAllText($testPath)) -notlike ('*' + $glass.Serial + '*')) 'serial not stored in baseline contents'
    $rendered = (Show-StorageComparison $latest $previous 6>&1 | Out-String)
    Assert-True ($rendered -match '-1\.00 MiB') 'decrease of 1 MiB displayed with sign'
    Assert-True ((Show-StorageComparison $previous $latest 6>&1 | Out-String) -match '\+1\.00 MiB') 'increase of 1 MiB displayed with sign'
    Assert-True ((Show-StorageComparison $latest $latest 6>&1 | Out-String) -match '前回比\s+0\.00 MiB') 'zero difference displayed'
    Assert-True ((Show-StorageComparison $latest $null 6>&1 | Out-String) -like '*初回測定*') 'initial measurement display'
}
finally {
    if ([IO.File]::Exists($testPath)) { [IO.File]::Delete($testPath) }
    if ([IO.Directory]::Exists($testDirectory)) { [IO.Directory]::Delete($testDirectory) }
}

Write-Output ("PASS Windows PowerShell storage checks: " + $checks)
