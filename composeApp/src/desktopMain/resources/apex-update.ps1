$ErrorActionPreference = 'Stop'
$parent = [Diagnostics.Process]::GetProcessById([int]$env:APEX_PARENT_ID)
$package = $env:APEX_PACKAGE
$launcher = $env:APEX_LAUNCHER
$engine = Join-Path ([Environment]::SystemDirectory) 'msiexec.exe'
$lock = [IO.File]::Open($package, 'Open', 'Read', 'Read')
try {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { $digest = [BitConverter]::ToString($sha.ComputeHash($lock)).Replace('-', '') }
    finally { $sha.Dispose() }
    if ($digest -ne $env:APEX_DIGEST) { exit 1 }
    [Console]::WriteLine('READY')
    if (!$parent.WaitForExit(60000)) { exit 2 }
    $code = -1
    try {
        $argsMsi = '/i ' + [char]34 + $package + [char]34 + ' /qn /norestart'
        $install = Start-Process -FilePath $engine -ArgumentList $argsMsi -WindowStyle Hidden -Wait -PassThru
        $code = $install.ExitCode
    } catch { $code = -1 }
} finally { $lock.Dispose() }
if ($code -notin 0,3010) {
    $null = (New-Object -ComObject WScript.Shell).Popup(('Falha ao atualizar o Apex. Tente novamente. (' + $code + ')'), 30, 'Apex', 48)
}
if (Test-Path -LiteralPath $launcher -PathType Leaf) {
    Start-Process -FilePath $launcher -WorkingDirectory (Split-Path -Parent $launcher)
}
