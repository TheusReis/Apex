#requires -Version 7.2
[CmdletBinding()]
param(
    [Parameter(Mandatory)][string] $Installer,
    [string] $NotesFile,
    [switch] $Publish
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot
$version = (Get-Content "$root/composeApp/Configuration/DesktopVersion.properties" -Raw | ConvertFrom-StringData).VERSION_NAME
$msi = Get-Item -LiteralPath $Installer
if ($msi.Name -cne "Apex-Windows-x64-$version.msi") { throw "Nome do MSI incompatível com $version" }
$secret = Join-Path $env:LOCALAPPDATA 'ApexRelease/update-key.dpapi'
$rsa = [Security.Cryptography.RSA]::Create()
try {
    $bytes = [Security.Cryptography.ProtectedData]::Unprotect([IO.File]::ReadAllBytes($secret), $null, 'CurrentUser')
    try { $rsa.ImportPkcs8PrivateKey($bytes, [ref]$null) } finally { [Array]::Clear($bytes, 0, $bytes.Length) }
    $public = [Convert]::ToBase64String($rsa.ExportSubjectPublicKeyInfo())
    $source = Get-Content "$root/composeApp/src/desktopMain/kotlin/com/nuvio/app/features/updater/ApexUpdate.kt" -Raw
    if (!$source.Contains($public)) { throw 'A chave de publicação não corresponde ao Apex.' }
    $hash = [Security.Cryptography.IncrementalHash]::CreateHash('SHA256')
    $inputFile = $msi.OpenRead()
    try {
        $hash.AppendData([Text.Encoding]::UTF8.GetBytes($msi.Name + [char]10))
        $buffer = [byte[]]::new(1048576)
        while (($n = $inputFile.Read($buffer, 0, $buffer.Length)) -gt 0) { $hash.AppendData($buffer, 0, $n) }
        $digest = $hash.GetHashAndReset()
    } finally { $inputFile.Dispose(); $hash.Dispose() }
    $padding = [Security.Cryptography.RSASignaturePadding]::Pkcs1
    $signature = $rsa.SignHash($digest, 'SHA256', $padding)
    if (!$rsa.VerifyHash($digest, $signature, 'SHA256', $padding)) { throw 'Assinatura inválida.' }
    [IO.File]::WriteAllBytes($msi.FullName + '.sig', $signature)
} finally { $rsa.Dispose() }
Get-FileHash $msi.FullName -Algorithm SHA256
if (!$Publish) { return }
if (!$NotesFile -or !(Test-Path -LiteralPath $NotesFile -PathType Leaf)) { throw 'Informe um arquivo de notas da versão.' }
$gh = if (Get-Command gh -ErrorAction SilentlyContinue) { 'gh' } else { Join-Path $env:LOCALAPPDATA 'ApexRelease/gh.exe' }
$tag = "v$version"
$head = git -C $root rev-parse HEAD
if (!$head -or (git -C $root status --porcelain)) { throw 'Revise as alterações locais antes de publicar.' }
$remote = & $gh api repos/TheusReis/Apex/commits/main --jq .sha
if ($LASTEXITCODE -ne 0 -or $remote -ne $head) { throw 'Envie os commits para main antes de publicar.' }
$flags = @()
if ($version.Contains('-')) { $flags += '--prerelease' }
& $gh release create $tag $msi.FullName ($msi.FullName + '.sig') --repo TheusReis/Apex --target $head --title "Apex $version" --notes-file $NotesFile --draft @flags
if ($LASTEXITCODE -ne 0) { throw 'Falha ao enviar o rascunho da versão.' }
foreach ($file in @($msi.FullName, ($msi.FullName + '.sig'))) {
    $asset = (& $gh release view $tag --repo TheusReis/Apex --json assets | ConvertFrom-Json).assets | Where-Object name -eq (Split-Path $file -Leaf)
    if (!$asset -or $asset.digest -ne ('sha256:' + (Get-FileHash $file).Hash)) { throw 'O arquivo remoto não passou na validação.' }
}
& $gh release edit $tag --repo TheusReis/Apex --draft=false
if ($LASTEXITCODE -ne 0) { throw 'Não foi possível publicar a versão.' }
