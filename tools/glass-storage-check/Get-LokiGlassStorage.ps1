[CmdletBinding()]
param(
    [string]$AdbPath,
    [string]$StateDirectory,
    [switch]$Pause,
    [switch]$NoSave
)

function Start-StorageAdb {
    param([string]$Path, [string]$Arguments)

    $start = New-Object System.Diagnostics.ProcessStartInfo
    $start.FileName = $Path
    $start.Arguments = $Arguments
    $start.UseShellExecute = $false
    $start.CreateNoWindow = $true
    $start.RedirectStandardOutput = $true
    $start.RedirectStandardError = $true
    return [System.Diagnostics.Process]::Start($start)
}

function Read-StorageFrameBytes {
    param($Stream, [int]$Count, [System.Diagnostics.Stopwatch]$Clock)

    $buffer = [byte[]]::new($Count)
    $offset = 0
    while ($offset -lt $Count) {
        $remaining = 9000 - [int]$Clock.ElapsedMilliseconds
        if ($remaining -le 0) { throw 'ADBのUSB端末一覧が時間内に返りませんでした。' }
        $task = $Stream.ReadAsync($buffer, $offset, $Count - $offset)
        if (!$task.Wait($remaining)) { throw 'ADBのUSB端末一覧が時間内に返りませんでした。' }
        $read = $task.GetAwaiter().GetResult()
        if ($read -eq 0) { throw 'ADBのUSB端末一覧を取得できません。Platform-Toolsの状態を確認してください。' }
        $offset += $read
    }
    return ,$buffer
}

function Get-StorageUsbInventory {
    param([string]$Path)

    $process = Start-StorageAdb $Path 'track-devices --proto-text'
    try {
        $clock = [System.Diagnostics.Stopwatch]::StartNew()
        $out = $process.StandardOutput.BaseStream
        $header = [Text.Encoding]::ASCII.GetString((Read-StorageFrameBytes $out 4 $clock))
        if ($header -notmatch '^[0-9a-fA-F]{4}$') { throw 'ADBのUSB端末一覧の形式が想定と異なります。' }
        $length = [Convert]::ToInt32($header, 16)
        [Text.Encoding]::UTF8.GetString((Read-StorageFrameBytes $out $length $clock))
    }
    finally {
        try { if (!$process.HasExited) { $process.Kill() } } catch {}
        $process.Dispose()
    }
}

function Select-StorageGlass {
    param([string]$Inventory)

    $candidates = @([regex]::Matches($Inventory, '(?ms)^[ \t]*device[ \t]*\{(?<fields>.*?)^[ \t]*\}') | ForEach-Object {
        $fields = $_.Groups['fields'].Value
        if ($fields -notmatch '(?m)^\s*connection_type:\s*USB\s*$') { return }
        if ($fields -notmatch '(?m)^\s*state:\s*DEVICE\s*$') { return }
        if ($fields -notmatch '(?m)^\s*model:\s*"RG[-_]glasses"\s*$') { return }
        $serial = [regex]::Match($fields, '(?m)^\s*serial:\s*"([A-Za-z0-9_-]{1,64})"\s*$').Groups[1].Value
        $transport = [regex]::Match($fields, '(?m)^\s*transport_id:\s*([1-9][0-9]{0,19})\s*$').Groups[1].Value
        if ($serial -and $transport) { [pscustomobject]@{ Serial = $serial; Transport = $transport } }
    })
    if ($candidates.Count -gt 1) { throw 'USB接続中のRG-glassesが複数あります。確認するグラス1台を残してください。' }
    if ($candidates.Count -eq 0) { throw 'USB接続で利用可能なRG-glassesが見つかりません。ケーブルとグラスのUSBデバッグ許可を確認してください。' }
    return $candidates[0]
}

function Read-StorageSnapshot {
    param([string]$Path, [string]$Transport)

    # Values are fixed fields from Android init and the /data filesystem. No log contents.
    $query = 'printf model=; getprop ro.product.model; printf cnss=; getprop init.svc.vendor.cnss_diag; printf logcatd=; getprop init.svc.logcatd; printf cnssPid=; getprop init.svc_debug_pid.vendor.cnss_diag; printf logcatdPid=; getprop init.svc_debug_pid.logcatd; printf boot=; cat /proc/sys/kernel/random/boot_id 2>/dev/null || echo; df -k /data'
    $process = Start-StorageAdb $Path ('-t {0} shell "{1}"' -f $Transport, $query)
    try {
        $stdout = $process.StandardOutput.ReadToEndAsync()
        $stderr = $process.StandardError.ReadToEndAsync()
        if (!$process.WaitForExit(9000)) { throw 'グラスからの応答が時間内に届きませんでした。' }
        if ($process.ExitCode -ne 0) { throw 'グラスの空き容量を取得できません。USB接続と起動状態を確認してください。' }
        return Convert-StorageSnapshot ($stdout.GetAwaiter().GetResult())
    }
    finally {
        try { if (!$process.HasExited) { $process.Kill() } } catch {}
        $process.Dispose()
    }
}

function Convert-StorageSnapshot {
    param([string]$Output)

    $fields = @{}
    foreach ($line in ($Output -split '\r?\n')) {
        if ($line -match '^(model|cnss|logcatd|cnssPid|logcatdPid|boot)=(.*)$') { $fields[$Matches[1]] = $Matches[2].Trim() }
    }
    if ($fields.model -notmatch '^RG[-_]glasses$') { throw '応答した端末がRG-glassesと一致しませんでした。もう一度確認してください。' }
    # Rokid reports /data through the same data partition mounted at Android/obb.
    $disk = [regex]::Match($Output, '(?m)^\S+[ \t]+(\d+)[ \t]+\d+[ \t]+(\d+)[ \t]+\d+%[ \t]+/\S*')
    if (!$disk.Success) { throw 'グラスの空き容量を読み取れませんでした。' }
    $total = [long]$disk.Groups[1].Value
    $free = [long]$disk.Groups[2].Value
    if ($total -le 0 -or $free -gt $total -or $total -gt ([long]::MaxValue / 1024)) { throw 'グラスの容量応答を確認できませんでした。' }
    [pscustomobject]@{
        TimeUtc = [DateTimeOffset]::UtcNow.ToString('o')
        TotalKiB = $total
        FreeKiB = $free
        Boot = if ($fields.boot -match '^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$') { $fields.boot } else { '' }
        Cnss = if ($fields.cnss -in @('running','stopped','restarting','stopping')) { $fields.cnss } else { 'unknown' }
        Logcatd = if ($fields.logcatd -in @('running','stopped','restarting','stopping')) { $fields.logcatd } else { 'unknown' }
        CnssPid = if ($fields.cnss -eq 'running' -and $fields.cnssPid -match '^[1-9][0-9]{0,9}$') { $fields.cnssPid } else { '' }
        LogcatdPid = if ($fields.logcatd -eq 'running' -and $fields.logcatdPid -match '^[1-9][0-9]{0,9}$') { $fields.logcatdPid } else { '' }
    }
}

function Compare-StorageService {
    param([string]$Current, [string]$Previous, [string]$PidNow, [string]$PidBefore, [string]$BootNow, [string]$BootBefore)

    switch ($Current) {
        'stopped' {
            if ($Previous -eq 'running') { return '停止中（前回は稼働中）' }
            return '停止中'
        }
        'restarting' { return '再起動中' }
        'stopping' { return '停止処理中' }
        'running' {
            if ($Previous -eq 'stopped' -or $Previous -eq 'stopping') { return '稼働中（前回の停止状態から再開）' }
            if ($Previous -eq 'restarting') { return '稼働中（前回の再起動処理から復帰）' }
            if ($BootBefore -and $BootNow -and $BootBefore -ne $BootNow) { return '稼働中（前回の確認後にグラスが再起動）' }
            if ($Previous -eq 'running' -and $PidBefore -and $PidNow -and $PidBefore -ne $PidNow) { return '稼働中（再開を検出。前回からプロセスが変化）' }
            if ($Previous -eq 'running' -and $PidBefore -and $PidNow -and $BootNow -and $BootBefore) { return '稼働中（前回との変化を検出せず）' }
            return '稼働中（前回から再開したかは不明）'
        }
        default { return '不明（端末から状態を取得できません）' }
    }
}

function Get-StorageBaselinePath {
    param([string]$Directory, [string]$Serial)

    $sha = [System.Security.Cryptography.SHA256]::Create()
    try { $hash = $sha.ComputeHash([Text.Encoding]::UTF8.GetBytes($Serial)) }
    finally { $sha.Dispose() }
    $id = ([BitConverter]::ToString($hash)).Replace('-', '').ToLowerInvariant()
    Join-Path ([IO.Path]::GetFullPath($Directory)) ($id + '.json')
}

function Read-StorageBaseline {
    param([string]$Path)

    if (!(Test-Path -LiteralPath $Path -PathType Leaf)) { return $null }
    try {
        $old = [IO.File]::ReadAllText($Path) | ConvertFrom-Json
        if ($old.TotalKiB -isnot [ValueType] -or $old.FreeKiB -isnot [ValueType]) { throw 'invalid numbers' }
        if ($old.TotalKiB -le 0 -or $old.FreeKiB -lt 0 -or $old.FreeKiB -gt $old.TotalKiB) { throw 'invalid capacity' }
        $when = [DateTimeOffset]::Parse($old.TimeUtc, [Globalization.CultureInfo]::InvariantCulture)
        if ($when -gt [DateTimeOffset]::UtcNow.AddMinutes(1)) { throw 'invalid date' }
        return $old
    }
    catch {
        Write-Warning '前回の測定記録を読み取れませんでした。今回を比較の基準にします。'
        return $null
    }
}

function Save-StorageBaseline {
    param([string]$Path, $Snapshot)

    $directory = [IO.Path]::GetDirectoryName($Path)
    $null = [IO.Directory]::CreateDirectory($directory)
    $temporary = Join-Path $directory ([Guid]::NewGuid().ToString('N') + '.tmp')
    try {
        [IO.File]::WriteAllText($temporary, ($Snapshot | ConvertTo-Json -Compress), [Text.UTF8Encoding]::new($false))
        if ([IO.File]::Exists($Path)) { [IO.File]::Replace($temporary, $Path, [NullString]::Value) }
        else { [IO.File]::Move($temporary, $Path) }
    }
    finally {
        if ([IO.File]::Exists($temporary)) { [IO.File]::Delete($temporary) }
    }
}

function Show-StorageComparison {
    param($Snapshot, $Previous)

    $freeBytes = [long]$Snapshot.FreeKiB * 1024
    $freeGiB = $freeBytes / 1GB
    $totalGiB = ([long]$Snapshot.TotalKiB * 1024) / 1GB
    $when = [DateTimeOffset]::Parse($Snapshot.TimeUtc).ToOffset([TimeSpan]::FromHours(9))
    Write-Host 'グラスの空き容量'
    Write-Host ('測定日時　{0:yyyy/MM/dd HH:mm:ss} JST' -f $when)
    Write-Host ('空き　{0:N2} GiB / {1:N2} GiB（{2:N0} バイト）' -f $freeGiB, $totalGiB, $freeBytes)
    if ($null -ne $Previous) {
        $previousWhen = [DateTimeOffset]::Parse($Previous.TimeUtc).ToOffset([TimeSpan]::FromHours(9))
        if ($Snapshot.TotalKiB -eq $Previous.TotalKiB) {
            $delta = ([long]$Snapshot.FreeKiB - [long]$Previous.FreeKiB) * 1024
            Write-Host ('前回比　{0:+0.00;-0.00;0.00} MiB（{1:+#,0;-#,0;0} バイト）　前回 {2:MM/dd HH:mm:ss} JST' -f ($delta / 1MB), $delta, $previousWhen)
        } else {
            Write-Host '前回比　グラスの総容量が前回と異なるため、今回を新しい基準にします。'
        }
    } else {
        Write-Host '前回比　初回測定です。次回から差分を表示します。'
        $Previous = [pscustomobject]@{ Cnss = ''; Logcatd = ''; CnssPid = ''; LogcatdPid = ''; Boot = '' }
    }
    $cnss = Compare-StorageService $Snapshot.Cnss $Previous.Cnss $Snapshot.CnssPid $Previous.CnssPid $Snapshot.Boot $Previous.Boot
    $logcatd = Compare-StorageService $Snapshot.Logcatd $Previous.Logcatd $Snapshot.LogcatdPid $Previous.LogcatdPid $Snapshot.Boot $Previous.Boot
    Write-Host ''
    Write-Host ('Wi-Fi診断ログ（cnss_diag）　' + $cnss)
    Write-Host ('通常ログ保存（logcatd）　' + $logcatd)
}

function Invoke-LokiGlassStorageCheck {
    param([string]$Path, [string]$Directory, [switch]$SkipSave)

    if (!(Test-Path -LiteralPath $Path -PathType Leaf)) { throw 'ADBが見つかりません。Android SDKのPlatform-Toolsの場所を確認してください。' }
    $glass = Select-StorageGlass (Get-StorageUsbInventory $Path)
    $snapshot = Read-StorageSnapshot $Path $glass.Transport
    $statePath = Get-StorageBaselinePath $Directory $glass.Serial
    $previous = Read-StorageBaseline $statePath
    Show-StorageComparison $snapshot $previous
    if (!$SkipSave) {
        try { Save-StorageBaseline $statePath $snapshot }
        catch { Write-Warning '今回の測定をPCに保存できませんでした。次回は前回の記録を使います。' }
    }
}

if ($MyInvocation.InvocationName -ne '.') {
    $result = 0
    try {
        if (!$AdbPath) {
            $localAppData = [Environment]::GetFolderPath('LocalApplicationData')
            if (!$localAppData) { throw 'ADBの場所を取得できませんでした。' }
            $AdbPath = Join-Path $localAppData 'Android\Sdk\platform-tools\adb.exe'
        }
        if (!$StateDirectory) {
            $scriptDirectory = if ($PSScriptRoot) { $PSScriptRoot } else { Split-Path -Parent $MyInvocation.MyCommand.Path }
            $StateDirectory = Join-Path $scriptDirectory '..\..\.build-glass-storage-check'
        }
        Invoke-LokiGlassStorageCheck $AdbPath $StateDirectory -SkipSave:$NoSave
    }
    catch {
        $result = 1
        # All expected device errors are already framed above without serial numbers.
        $message = $_.Exception.Message
        if ($message -notmatch '^(ADB|USB|グラス|応答した端末)') { $message = '端末の状態を確認できませんでした。ケーブルとADBの状態を確認してください。' }
        Write-Host $message
    }
    if ($Pause) { [void](Read-Host 'Enterキーで閉じる') }
    exit $result
}
