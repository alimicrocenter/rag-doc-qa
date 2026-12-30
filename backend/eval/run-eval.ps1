# Asks every question in tricky-questions.json and saves the answers in eval/results/.
# Start the app first, then run from the backend folder:
#   powershell -ExecutionPolicy Bypass -File eval\run-eval.ps1 -Label before
# Only one test:  ... -Label rewrite-on -Only 9
param(
    [string]$Label = "run",
    [string]$Only = "",
    [Parameter(Mandatory)][string]$Email,
    [Parameter(Mandatory)][string]$Password,
    [string]$BaseUrl = "http://localhost:8080"
)

$ErrorActionPreference = "Stop"
$utf8 = New-Object System.Text.UTF8Encoding $false

# Windows PowerShell 5.1 reads JSON responses with the wrong encoding (Arabic breaks),
# so send and read the raw UTF-8 bytes ourselves.
function Invoke-Api([string]$Method, [string]$Path, $Body) {
    $request = @{ Uri = "$BaseUrl$Path"; Method = $Method; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $Body) {
        $request.ContentType = "application/json; charset=utf-8"
        $request.Body = $utf8.GetBytes(($Body | ConvertTo-Json -Compress))
    }
    $response = Invoke-WebRequest @request
    $result = ConvertFrom-Json $utf8.GetString($response.RawContentStream.ToArray())
    return $result
}
$login = Invoke-Api "POST" "/api/auth/login" @{ email = $Email; password = $Password }
$headers = @{ Authorization = "Bearer $($login.token)" }
$tests = Get-Content (Join-Path $PSScriptRoot "tricky-questions.json") -Raw -Encoding UTF8 | ConvertFrom-Json

# filename -> id of its newest READY copy
$docIds = @{}
foreach ($doc in @(Invoke-Api "GET" "/api/documents" $null) | Sort-Object id -Descending) {
    if ($doc.status -eq "READY" -and -not $docIds.ContainsKey($doc.filename)) {
        $docIds[$doc.filename] = $doc.id
    }
}

$lines = New-Object System.Collections.Generic.List[string]
$lines.Add("# Eval: $Label ($(Get-Date -Format 'yyyy-MM-dd HH:mm'))")

foreach ($test in $tests) {
    if ($Only -and -not $test.name.StartsWith("$Only.")) { continue }
    $documentId = $docIds[$test.file]
    if ($null -eq $documentId) {
        Write-Warning "No READY document named $($test.file), skipping '$($test.name)'"
        continue
    }
    $lines.Add("")
    $lines.Add("## $($test.name)")
    $lines.Add("Expected: $($test.expect)")

    $sessionId = $null
    foreach ($question in $test.questions) {
        Write-Host "$($test.name): $question"
        $lines.Add("")
        $lines.Add("- **Q:** $question")
        try {
            $answer = Invoke-Api "POST" "/api/chat" @{ question = $question; documentIds = @($documentId); sessionId = $sessionId }
            $sessionId = $answer.sessionId
            $cited = (@($answer.sources) | ForEach-Object { "[$($_.number)] p$($_.page)" }) -join ", "
            if (-not $cited) { $cited = "none" }
            $lines.Add("- **A:** $($answer.answer)")
            $lines.Add("- _Sources: $cited | chunks: $($answer.chunksUsed) | $($answer.elapsedMs) ms_")
        } catch {
            $lines.Add("- **ERROR:** $($_.Exception.Message) $($_.ErrorDetails.Message)")
        }
    }
}

$dir = Join-Path $PSScriptRoot "results"
New-Item -ItemType Directory -Force $dir | Out-Null
$file = Join-Path $dir ("{0}-{1}.md" -f (Get-Date -Format "yyyyMMdd-HHmm"), $Label)
[System.IO.File]::WriteAllLines($file, $lines, $utf8)
Write-Host "Saved $file"