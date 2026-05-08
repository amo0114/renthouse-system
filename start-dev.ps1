param(
    [ValidateSet("h5", "admin")]
    [string]$Frontend,

    [ValidateSet("npm", "pnpm")]
    [string]$PackageManager = "npm",

    [switch]$SkipBackend,
    [switch]$SkipFrontend,
    [switch]$Local,
    [switch]$DryRun
)

$ErrorActionPreference = "Stop"

function Load-DotEnv {
    param(
        [string]$EnvFilePath
    )

    if (-not (Test-Path -LiteralPath $EnvFilePath)) {
        Write-Warning ".env file not found at: $EnvFilePath — skipping."
        return 0
    }

    $count = 0
    Get-Content -LiteralPath $EnvFilePath -Encoding UTF8 | ForEach-Object {
        $line = $_.Trim()
        if ($line -eq "" -or $line.StartsWith("#")) { return }

        $eqIndex = $line.IndexOf("=")
        if ($eqIndex -lt 1) { return }

        $key = $line.Substring(0, $eqIndex).Trim()
        $value = $line.Substring($eqIndex + 1).Trim()

        # Remove surrounding quotes if present
        if (($value.StartsWith('"') -and $value.EndsWith('"')) -or
            ($value.StartsWith("'") -and $value.EndsWith("'"))) {
            $value = $value.Substring(1, $value.Length - 2)
        }

        [System.Environment]::SetEnvironmentVariable($key, $value, "Process")
        $count++
    }

    return $count
}

function Assert-PathExists {
    param(
        [string]$Path,
        [string]$Description
    )

    if (-not (Test-Path -LiteralPath $Path)) {
        throw "$Description not found: $Path"
    }
}

function Assert-CommandExists {
    param(
        [string]$CommandName,
        [string]$Hint
    )

    if (-not (Get-Command $CommandName -ErrorAction SilentlyContinue)) {
        throw "Required command '$CommandName' was not found. $Hint"
    }
}

function Select-FrontendInteractively {
    param([string]$CurrentFrontend)

    if ($CurrentFrontend) {
        return $CurrentFrontend
    }

    Write-Host ""
    Write-Host "Select frontend to start:"
    Write-Host "  1) h5"
    Write-Host "  2) admin"

    while ($true) {
        $choice = Read-Host "Enter 1 or 2"
        switch ($choice) {
            "1" { return "h5" }
            "2" { return "admin" }
            default { Write-Warning "Invalid choice. Please enter 1 or 2." }
        }
    }
}

function Get-FrontendPort {
    param([string]$FrontendName)

    switch ($FrontendName) {
        "h5" { return 5173 }
        "admin" { return 3000 }
        default { return 0 }
    }
}

function Start-DevWindow {
    param(
        [string]$Title,
        [string]$WorkingDirectory,
        [string]$Command,
        [switch]$DryRunMode
    )

    $safeTitle = $Title.Replace("'", "''")
    $safeWorkingDirectory = $WorkingDirectory.Replace("'", "''")
    $windowScript = "`$Host.UI.RawUI.WindowTitle = '$safeTitle'; Set-Location -LiteralPath '$safeWorkingDirectory'; $Command"

    if ($DryRunMode) {
        Write-Host "[dry-run] $Title"
        Write-Host "  cd $WorkingDirectory"
        Write-Host "  $Command"
        return
    }

    Start-Process -FilePath "powershell.exe" -ArgumentList @(
        "-NoExit",
        "-ExecutionPolicy", "Bypass",
        "-Command", $windowScript
    ) | Out-Null
}

$workspaceRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
$envFileName = if ($Local) { ".env.local" } else { ".env" }
$envFile = Join-Path $workspaceRoot $envFileName
$backendDir = Join-Path $workspaceRoot "backend"
$backendCommandFile = Join-Path $backendDir "mvnw.cmd"

if (-not $SkipBackend) {
    $envCount = Load-DotEnv -EnvFilePath $envFile
    if ($envCount -gt 0) {
        Write-Host "Loaded $envCount variable(s) from $envFileName"
    }
}

if (-not $SkipFrontend) {
    $Frontend = Select-FrontendInteractively -CurrentFrontend $Frontend
}

if (-not $SkipFrontend) {
    Assert-CommandExists -CommandName $PackageManager -Hint "Install Node.js and make sure $PackageManager is in PATH."
}

if ($SkipBackend -and $SkipFrontend) {
    throw "Nothing to start. Remove -SkipBackend or -SkipFrontend."
}

if (-not $SkipBackend) {
    Assert-PathExists -Path $backendDir -Description "Backend directory"
    Assert-PathExists -Path $backendCommandFile -Description "Maven wrapper"

    # Switch to JDK 21 for the backend build
    $javaHome = "E:\dev-tools\Java\jdk21"
    if (Test-Path -LiteralPath $javaHome) {
        $env:JAVA_HOME = $javaHome
        $env:PATH = "$javaHome\bin;$env:PATH"
        Write-Host "JAVA_HOME set to $javaHome"
    } else {
        Write-Warning "JDK 21 not found at $javaHome — using system default."
    }

    Start-DevWindow -Title "rent-house-backend" -WorkingDirectory $backendDir -Command "& '.\mvnw.cmd' spring-boot:run" -DryRunMode:$DryRun
}

if (-not $SkipFrontend) {
    $frontendDir = Join-Path $workspaceRoot $Frontend
    $frontendPackageJson = Join-Path $frontendDir "package.json"
    $frontendNodeModules = Join-Path $frontendDir "node_modules"

    Assert-PathExists -Path $frontendDir -Description "Frontend directory"
    Assert-PathExists -Path $frontendPackageJson -Description "Frontend package.json"

    if (-not (Test-Path -LiteralPath $frontendNodeModules)) {
        Write-Warning "node_modules was not found in '$Frontend'. If startup fails, run '$PackageManager install' there first."
    }

    $frontendCommand = switch ($PackageManager) {
        "npm" { "npm.cmd run dev" }
        "pnpm" { "pnpm.cmd run dev" }
    }

    Start-DevWindow -Title "rent-house-$Frontend" -WorkingDirectory $frontendDir -Command $frontendCommand -DryRunMode:$DryRun
}

Write-Host ""
Write-Host "Startup request submitted."

if (-not $SkipBackend) {
    Write-Host "- Backend target:  http://localhost:8080"
}

if (-not $SkipFrontend) {
    $frontendPort = Get-FrontendPort -FrontendName $Frontend
    if ($frontendPort -gt 0) {
        Write-Host "- Frontend target: http://localhost:$frontendPort ($Frontend)"
    } else {
        Write-Host "- Frontend target: $Frontend"
    }
}

if ($DryRun) {
    Write-Host ""
    Write-Host "Dry run mode only. No new terminal windows were started."
}
