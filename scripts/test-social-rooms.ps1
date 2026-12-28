param([string]$DenoPath)
$ErrorActionPreference = 'Stop'
$previousJavaHome = $env:JAVA_HOME
$previousDeno = $env:NUVIO_TEST_DENO
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    if (-not $env:JAVA_HOME) {
        $jdk = Get-ChildItem "$env:LOCALAPPDATA/NuvioBuild/java/jdk-25*" -Directory -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending | Select-Object -First 1
        if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
    }
    if (-not $DenoPath) {
        $DenoPath = (Get-Command deno.exe -ErrorAction SilentlyContinue).Source
        if (-not $DenoPath) {
            $DenoPath = (Get-Item "$env:LOCALAPPDATA/npm-cache/_npx/*/node_modules/@deno/win32-x64/deno.exe" -ErrorAction SilentlyContinue |
                Sort-Object LastWriteTime -Descending | Select-Object -First 1).FullName
        }
    }
    if (-not $DenoPath) { throw 'Instale Deno ou informe -DenoPath.' }
    $env:NUVIO_TEST_DENO = (Resolve-Path -LiteralPath $DenoPath).Path
    New-Item -ItemType Directory -Force -Path build | Out-Null
    # Isolate class output from desktop hot reload.
    @"
gradle.beforeProject { p ->
    if (p.path == ':composeApp' || p.path == ':desktopSentry') {
        p.layout.buildDirectory.set(new File(p.rootDir, "build/room-isolated/" + p.name))
    }
}
"@ | Set-Content build/room-isolation.gradle -Encoding ascii
    $arguments = @('--configure-on-demand','--no-configuration-cache','--console=plain',
        '-I','build/room-isolation.gradle','-Pkotlin.compiler.execution.strategy=in-process',
        '-Pkotlin.incremental=false',':composeApp:desktopTest','--rerun',
        '--tests','com.nuvio.app.SocialRoomClientsTest','--tests','com.nuvio.app.SocialRoomsTest',
        '--tests','com.nuvio.app.SocialBoardTest','--tests','com.nuvio.app.SocialTest',
        '--tests','com.nuvio.app.SocialProfilePresentationTest',
        '--tests','com.nuvio.app.features.party.PartyChatTest','--tests','com.nuvio.app.features.party.PartyScreenTest',
        '--tests','com.nuvio.app.features.party.PartyStreamTest','--tests','com.nuvio.app.features.party.PartySyncTest',
        '-x',':composeApp:buildWindowsPlayerBridge','-x',':composeApp:prepareWindowsPlayerRuntime',
        '-x',':composeApp:generateWindowsPlayerRuntimeIndex')
    & .\gradlew.bat @arguments
    if ($LASTEXITCODE) { throw 'Falha na validação desktop das salas.' }
    $result = [xml](Get-Content 'build/room-isolated/composeApp/test-results/desktopTest/TEST-com.nuvio.app.SocialRoomClientsTest.xml' -Raw)
    if ($result.testsuite.skipped -ne '0') { throw 'O teste com dois clientes não foi executado.' }
    Write-Host 'Teste concluído. Capturas disponíveis em composeApp/build/social-*.png.'
} finally {
    $env:JAVA_HOME = $previousJavaHome
    $env:NUVIO_TEST_DENO = $previousDeno
    Pop-Location
}
