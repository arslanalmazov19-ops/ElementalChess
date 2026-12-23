[CmdletBinding()]
param(
    [Parameter(Mandatory)] [string] $Evidence,
    [Parameter(Mandatory)] [string] $PreviousInstaller
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$version = [string]([xml](Get-Content -Raw (Join-Path $root 'pom.xml'))).project.version
$candidate = Join-Path $root "dist/ElementalChess-$version.exe"
$compilerJava = Join-Path $env:JAVA_HOME 'bin/java.exe'
$fixtures = Join-Path $root 'elementalchess-app/target/test-classes'
$fixture = 'com.elementalchess.app.InstallerProfileFixture'
$module = 'com.elementalchess.app'
$nativeAccess = '--enable-native-access=javafx.graphics,org.xerial.sqlitejdbc'
$installerProduct = $null

function Get-ElementalChessInstallation {
    Get-ItemProperty 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*',
        'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*',
        'HKLM:\Software\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue |
        Where-Object DisplayName -eq 'ElementalChess'
}

function Install-Package([string] $file, [string] $label) {
    $log = Join-Path $Evidence "$label-msi.log"
    $arguments = '/quiet INSTALLDIR="' + $installDir + '" /l*v "' + $log + '"'
    $setup = Start-Process -FilePath $file -ArgumentList $arguments -Wait -PassThru -WindowStyle Hidden
    $entry = @(Get-ElementalChessInstallation)
    if ($entry.Count -eq 1 -and $entry[0].PSChildName -match '^\{[A-F0-9-]+\}$') {
        $script:installerProduct = $entry[0].PSChildName
    }
    if ($setup.ExitCode -ne 0 -or $entry.Count -ne 1 -or -not (Test-Path -LiteralPath $launcher)) {
        if (Test-Path -LiteralPath $log) { Get-Content -LiteralPath $log -Tail 18 }
        throw "$label setup failed, MSI exit $($setup.ExitCode)."
    }
    "Installed $label ($($entry[0].DisplayVersion))."
}

function Uninstall-Package([string] $label) {
    if (-not $script:installerProduct) { throw 'Could not identify the disposable product.' }
    $log = Join-Path $Evidence "$label-uninstall.log"
    $arguments = '/x ' + $script:installerProduct + ' /quiet /l*v "' + $log + '"'
    $uninstall = Start-Process -FilePath "$env:SystemRoot/System32/msiexec.exe" -ArgumentList $arguments -Wait -PassThru -WindowStyle Hidden
    if ($uninstall.ExitCode -ne 0 -or (Test-Path -LiteralPath $launcher) -or (Get-ElementalChessInstallation)) {
        throw "$label uninstall failed, MSI exit $($uninstall.ExitCode)."
    }
    $script:installerProduct = $null
    if (-not (Test-Path -LiteralPath $db)) { throw "$label uninstall removed the profile." }
    "$label uninstall retained the disposable profile."
}

function Check-Shortcuts {
    foreach ($folder in @([Environment]::GetFolderPath('Desktop'), [Environment]::GetFolderPath('StartMenu'))) {
        if (-not $folder -or -not (Get-ChildItem -LiteralPath $folder -Filter 'ElementalChess.lnk' -Recurse -ErrorAction SilentlyContinue)) {
            throw "ElementalChess shortcut missing under $folder."
        }
    }
}

function Start-BundledApplication([string] $label) {
    $out = Join-Path $Evidence "$label-launch.log"
    $err = Join-Path $Evidence "$label-launch.err"
    $oldPath = $env:Path
    $oldJavaHome = $env:JAVA_HOME
    $oldOptions = $env:JAVA_TOOL_OPTIONS
    $process = $null
    try {
        $env:Path = "$env:SystemRoot\System32;$env:SystemRoot"
        $env:JAVA_HOME = $null
        $env:JAVA_TOOL_OPTIONS = '-Duser.home="' + $testHome + '" -Xlog:class+load=info --illegal-native-access=deny'
        if (Get-Command java.exe -ErrorAction SilentlyContinue) { throw 'External Java is on PATH.' }
        $process = Start-Process -FilePath $launcher -WindowStyle Hidden -PassThru -RedirectStandardOutput $out -RedirectStandardError $err
        for ($attempt = 0; $attempt -lt 80; $attempt++) {
            Start-Sleep -Milliseconds 500
            if ($process.HasExited -or (Select-String -LiteralPath $out -Pattern 'com.elementalchess.app.AccountController source: jrt:/com.elementalchess.app' -SimpleMatch -Quiet)) { break }
        }
        if ($process.HasExited -or -not (Test-Path -LiteralPath $db) -or
            -not (Select-String -LiteralPath $out -Pattern 'com.elementalchess.app.AccountController source: jrt:/com.elementalchess.app' -SimpleMatch -Quiet) -or
            (Select-String -LiteralPath $err -Pattern 'Exception|Could not load' -Quiet)) {
            Get-Content -LiteralPath $err -Tail 24
            throw "$label did not load the FXML account controller from the bundled module."
        }
        "$label launched with the linked runtime and opened the SQLite profile."
    } finally {
        if ($process -and -not $process.HasExited) {
            if (-not $process.CloseMainWindow() -or -not $process.WaitForExit(2500)) {
                Stop-Process -Id $process.Id
                $process.WaitForExit()
            }
        }
        $env:JAVA_TOOL_OPTIONS = $oldOptions
        $env:JAVA_HOME = $oldJavaHome
        $env:Path = $oldPath
    }
}

if ((Get-ElementalChessInstallation) -or (Test-Path -LiteralPath (Join-Path $env:LOCALAPPDATA 'ElementalChess/ElementalChess.exe'))) {
    throw 'An existing ElementalChess installation was detected. Use a disposable Windows runner or user.'
}
$Evidence = [IO.Path]::GetFullPath($Evidence)
if (Test-Path -LiteralPath $Evidence) { throw 'Specify a new evidence directory.' }
New-Item -ItemType Directory -Path $Evidence | Out-Null

$env:ELEMENTALCHESS_FIXTURE_PASSWORD = [guid]::NewGuid().ToString()
try {
    foreach ($scenario in @('fresh','upgrade')) {
        $installDir = Join-Path $Evidence "$scenario-install"
        $launcher = Join-Path $installDir 'ElementalChess.exe'
        $testHome = Join-Path $Evidence "$scenario-profile"
        $db = Join-Path $testHome '.elementalchess/elementalchess.db'
        New-Item -ItemType Directory -Path $testHome | Out-Null
        if ($scenario -eq 'upgrade') {
            Install-Package $PreviousInstaller 'baseline-v1.0.1'
            $oldJars = (Get-ChildItem -LiteralPath (Join-Path $installDir 'app') -Filter '*.jar').FullName -join ';'
            & $compilerJava --enable-native-access=ALL-UNNAMED -cp "$oldJars;$fixtures" $fixture $db seed
            if ($LASTEXITCODE -ne 0) { throw 'Failed to seed the v1.0.1 installation.' }
            $before = (Get-FileHash -LiteralPath $db).Hash
        }
        Install-Package $candidate "$scenario-v$version"
        $registered = Get-ElementalChessInstallation
        if ($registered.DisplayVersion -ne $version) { throw 'The registered version is incorrect.' }
        Check-Shortcuts
        if ($scenario -eq 'upgrade' -and ((Get-FileHash -LiteralPath $db).Hash -ne $before -or
            (Test-Path -LiteralPath (Join-Path $installDir 'app/elementalchess-app-1.0.1.jar')))) {
            throw 'The upgrade changed the profile or left its old application JAR.'
        }
        Start-BundledApplication "$scenario-v$version"
        $bundled = Join-Path $installDir 'runtime/bin/java.exe'
        $modules = & $bundled --list-modules
        if ($LASTEXITCODE -ne 0 -or $modules -notcontains "$module@$version" -or
            -not ($modules -match '^org\.xerial\.sqlitejdbc@')) { throw 'The installed runtime is missing named modules.' }
        if ($scenario -eq 'fresh') {
            & $bundled $nativeAccess --illegal-native-access=deny --patch-module "$module=$fixtures" --module "$module/$fixture" $db seed
            if ($LASTEXITCODE -ne 0) { throw 'Failed to create the disposable account in the fresh installation.' }
            Start-BundledApplication "reopen-v$version"
        }
        & $bundled $nativeAccess --illegal-native-access=deny --patch-module "$module=$fixtures" --module "$module/$fixture" $db restore
        if ($LASTEXITCODE -ne 0) { throw 'The installed account or encrypted archive could not be restored.' }
        Uninstall-Package "$scenario-v$version"
    }
} finally {
    Remove-Item Env:ELEMENTALCHESS_FIXTURE_PASSWORD -ErrorAction SilentlyContinue
    if ($installerProduct) {
        $cleanup = Start-Process -FilePath "$env:SystemRoot/System32/msiexec.exe" -ArgumentList "/x $installerProduct /quiet" -Wait -PassThru -WindowStyle Hidden
        if ($cleanup.ExitCode -ne 0) { Write-Warning "Disposable installer cleanup returned $($cleanup.ExitCode)." }
    }
}
