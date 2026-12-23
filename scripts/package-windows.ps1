[CmdletBinding()]
param([string] $WixBin)

$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT') { throw 'Build the Windows installer on Windows.' }
if (-not $env:JAVA_HOME) { throw 'Set JAVA_HOME to a Windows JDK 25 installation.' }
$jdk = (Resolve-Path -LiteralPath $env:JAVA_HOME).Path
$java = Join-Path $jdk 'bin/java.exe'
$jpackage = Join-Path $jdk 'bin/jpackage.exe'
if (-not (Test-Path -LiteralPath $jpackage)) { throw 'The selected JDK has no jpackage.' }
$javaInfo = (& $java --version) -join "`n"
if ($LASTEXITCODE -ne 0 -or $javaInfo -notmatch '(?m)^(?:java|openjdk) 25(?:[.\s]|$)') {
    throw 'The Windows package requires Java 25.'
}
if ($WixBin) { $env:Path = "$(Resolve-Path -LiteralPath $WixBin);$env:Path" }
if (-not (Get-Command candle.exe -ErrorAction SilentlyContinue) -or
    -not (Get-Command light.exe -ErrorAction SilentlyContinue)) {
    throw 'Add the WiX 3.14 bin directory to PATH or use -WixBin.'
}

$root = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $root
try {
    & .\mvnw.cmd -B -Pwindows-installer clean verify
    if ($LASTEXITCODE -ne 0) { throw 'Maven verification failed.' }

    $project = [xml](Get-Content -LiteralPath 'pom.xml' -Raw)
    $version = [string]$project.project.version
    $inputDir = Join-Path $root 'elementalchess-app/target/installer-input'
    $packageDir = Join-Path $root 'elementalchess-app/target/windows-package'
    $dist = Join-Path $root 'dist'
    $mainJar = "elementalchess-app-$version.jar"
    Copy-Item -LiteralPath (Join-Path $root "elementalchess-app/target/$mainJar") -Destination $inputDir
    New-Item -ItemType Directory -Force -Path $packageDir | Out-Null

    $package = @('--name','ElementalChess','--app-version',$version,'--vendor','ElementalChess',
        '--description','Local Classic and Elemental Chess with an encrypted game archive',
        '--input',$inputDir,'--dest',$packageDir,'--main-jar',$mainJar,
        '--main-class','com.elementalchess.app.Launcher',
        '--add-modules','java.desktop,java.logging,java.prefs,java.scripting,java.sql,java.xml,jdk.charsets,jdk.jfr,jdk.unsupported',
        '--java-options','--enable-native-access=ALL-UNNAMED',
        '--type','exe','--win-shortcut','--win-menu','--win-menu-group','ElementalChess',
        '--win-dir-chooser','--win-per-user-install','--win-upgrade-uuid','491eaf1c-3f30-40f5-bc09-cfd02b3a3ef4')
    & $jpackage @package
    if ($LASTEXITCODE -ne 0) { throw 'jpackage failed.' }

    New-Item -ItemType Directory -Force -Path $dist | Out-Null
    $installer = Join-Path $dist "ElementalChess-$version.exe"
    $generated = Get-Item -LiteralPath (Join-Path $packageDir "ElementalChess-$version.exe")
    $generated.IsReadOnly = $false
    if (Test-Path -LiteralPath $installer) { (Get-Item -LiteralPath $installer).IsReadOnly = $false }
    Copy-Item -LiteralPath $generated.FullName -Destination $installer -Force
    $digest = (Get-FileHash -Algorithm SHA256 -LiteralPath $installer).Hash.ToLowerInvariant()
    "$digest  ElementalChess-$version.exe" | Set-Content -Encoding ascii -LiteralPath "$installer.sha256"
    Get-Item -LiteralPath $installer | Select-Object FullName, Length
    Get-Content -LiteralPath "$installer.sha256"
} finally {
    Pop-Location
}
