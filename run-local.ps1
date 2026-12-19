$envFile = Join-Path $PSScriptRoot ".env"

if (-not (Test-Path -LiteralPath $envFile -PathType Leaf)) {
    Write-Error "Required .env file not found at '$envFile'. Create it with DB_URL, DB_USER, DB_PASSWORD, and SUPABASE_URL."
    exit 1
}

foreach ($line in Get-Content -LiteralPath $envFile) {
    $trimmedLine = $line.Trim()
    if ([string]::IsNullOrWhiteSpace($trimmedLine) -or $trimmedLine.StartsWith("#")) {
        continue
    }

    $separator = $trimmedLine.IndexOf("=")
    if ($separator -lt 1) {
        continue
    }

    $name = $trimmedLine.Substring(0, $separator).Trim()
    $value = $trimmedLine.Substring($separator + 1).Trim()
    if (-not [string]::IsNullOrWhiteSpace($name)) {
        Set-Item -Path "Env:$name" -Value $value
    }
}

foreach ($name in @("DB_URL", "DB_USER", "DB_PASSWORD", "SUPABASE_URL")) {
    $variable = Get-Item -Path "Env:$name" -ErrorAction SilentlyContinue
    if ($null -eq $variable -or [string]::IsNullOrWhiteSpace($variable.Value)) {
        Write-Error "Required environment variable '$name' is missing or empty. Set it in '$envFile'."
        exit 1
    }
}

if ([string]::IsNullOrWhiteSpace($env:ADMIN_EMAILS)) {
    Write-Warning "ADMIN_EMAILS is empty. No accounts will have administrator access."
}

mvn spring-boot:run
exit $LASTEXITCODE
