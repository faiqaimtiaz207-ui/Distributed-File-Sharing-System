New-Item -ItemType Directory -Force -Path out | Out-Null
$files = Get-ChildItem -Path . -Recurse -Filter *.java | ForEach-Object { $_.FullName }
if ($files.Count -eq 0) {
    Write-Host "No Java source files found to compile."
    exit 1
}
javac -d out $files
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
