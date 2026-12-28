param([switch]$Components)

$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$localBuild = Join-Path $env:LOCALAPPDATA 'NuvioBuild'
$previousJavaHome = $env:JAVA_HOME
$previousJavaOptions = $env:JAVA_TOOL_OPTIONS

try {
    if (-not $env:JAVA_HOME -and -not (Get-Command java.exe -ErrorAction SilentlyContinue)) {
        $localJava = Join-Path $localBuild 'java'
        $jdk = Get-ChildItem -LiteralPath $localJava -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue |
            Where-Object { Test-Path -LiteralPath (Join-Path $_.FullName 'bin/java.exe') } |
            Sort-Object LastWriteTime -Descending | Select-Object -First 1
        if (-not $jdk) {
            throw 'Configure JAVA_HOME com um JDK para rodar o Gradle.'
        }
        $env:JAVA_HOME = $jdk.FullName
    }

    # Hot Reload starts another Gradle process, which needs the same desktop build options.
    $javaOptions = @($previousJavaOptions, '-Dorg.gradle.configureondemand=true',
        '-Dorg.gradle.configuration-cache=false', '--enable-native-access=ALL-UNNAMED')
    $previewArgs = @('-p', $repoRoot, ':composeApp:hotRunDesktop', '--auto', '--console=plain',
        '-Pcompose.reload.jbr.autoProvisioningEnabled=true')
    if ($Components) {
        $previewArgs += @('--mainClass', 'com.nuvio.app.UiPreviewKt',
            '-x', ':composeApp:buildWindowsPlayerBridge',
            '-x', ':composeApp:prepareWindowsPlayerRuntime',
            '-x', ':composeApp:generateWindowsPlayerRuntimeIndex')
    } else {
        # Match the Windows AWT access used by the normal desktop launcher.
        $javaOptions += @('--add-opens=java.desktop/java.awt=ALL-UNNAMED',
            '--add-opens=java.desktop/java.awt.event=ALL-UNNAMED',
            '--add-opens=java.desktop/sun.awt.windows=ALL-UNNAMED')
        $localVcvars = Join-Path $localBuild 'vcvars-nuvio.bat'
        $localWebView = Join-Path $localBuild 'webview'
        if (Test-Path -LiteralPath $localVcvars -PathType Leaf) {
            $previewArgs += "-Pnuvio.windows.vcvars.path=$localVcvars"
        }
        if (Test-Path -LiteralPath (Join-Path $localWebView 'build/native/include/WebView2.h') -PathType Leaf) {
            $previewArgs += "-Pnuvio.webview2.dir=$localWebView"
        }
    }

    $env:JAVA_TOOL_OPTIONS = ($javaOptions -join ' ').Trim()
    Push-Location $repoRoot
    try { & (Join-Path $repoRoot 'gradlew.bat') @previewArgs }
    finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
} finally {
    $env:JAVA_HOME = $previousJavaHome
    $env:JAVA_TOOL_OPTIONS = $previousJavaOptions
}
