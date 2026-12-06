[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:8080",
    [string]$Username = "demo",
    [string]$Password = "Demo@123"
)

$ErrorActionPreference = "Stop"
$OutputEncoding = [System.Text.Encoding]::UTF8
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [object]$Body = $null,
        [string]$Token = $null,
        [int]$Expected = 200
    )

    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $params = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        Headers = $headers
        UseBasicParsing = $true
        TimeoutSec = 20
    }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 8 -Compress
        $params["ContentType"] = "application/json; charset=utf-8"
        $params["Body"] = [System.Text.Encoding]::UTF8.GetBytes($json)
    }

    $status = 0
    $text = $null
    try {
        $response = Invoke-WebRequest @params
        $status = [int]$response.StatusCode
        $text = [System.Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray())
    }
    catch {
        $response = $_.Exception.Response
        if ($null -eq $response) { throw }
        $status = [int]$response.StatusCode
        if ($response.GetType().GetMethod("GetResponseStream")) {
            $stream = $response.GetResponseStream()
            $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
            $text = $reader.ReadToEnd()
            $reader.Dispose()
        }
        else {
            $text = [string]$_.ErrorDetails.Message
        }
    }

    if ($status -ne $Expected) {
        throw "Expected HTTP $Expected but got $status for $Method $Path. Body: $text"
    }
    if ([string]::IsNullOrWhiteSpace($text)) { return $null }
    return $text | ConvertFrom-Json
}

function Assert-Equal {
    param([object]$Actual, [object]$Expected, [string]$Message)
    if ("$Actual" -ne "$Expected") {
        throw "$Message (expected '$Expected', got '$Actual')"
    }
}

function Assert-True {
    param([bool]$Condition, [string]$Message)
    if (-not $Condition) { throw $Message }
}

Write-Host "== MeetingAction smoke ==" -ForegroundColor Cyan

# 1. health
$health = Invoke-Api -Method GET -Path "/api/health"
Assert-Equal $health.status "UP" "health status"
Write-Host "[1/14] health OK"

# 2. wrong password -> 401 AUTH_001
$bad = Invoke-Api -Method POST -Path "/api/auth/login" -Body @{ username = "demo"; password = "wrong-password" } -Expected 401
Assert-Equal $bad.code "AUTH_001" "wrong password code"
Write-Host "[2/14] wrong password 401 AUTH_001"

# 3. demo login
$login = Invoke-Api -Method POST -Path "/api/auth/login" -Body @{ username = $Username; password = $Password }
Assert-True ([string]::IsNullOrWhiteSpace($login.token) -eq $false) "login token is empty"
$token = $login.token
Write-Host "[3/14] demo login OK"

# 4. me
$me = Invoke-Api -Method GET -Path "/api/auth/me" -Token $token
Assert-Equal $me.username $Username "me.username"
Write-Host "[4/14] me OK"

# 5. create
$rawLines = @(
    "[00:00] 梁峻豪：今天确认 Alpha 冲刺的接口冻结范围和责任人。",
    "[00:15] 王劲松：前端先按契约接登录、工作台和会议详情，Mock 只保留兜底。",
    "[00:30] 陈晨：周五前补完答辩 PPT 初稿，接口文档我来校对。"
)
$stamp = Get-Date -Format "HHmmss"
$createBody = @{
    title = "12月5日冒烟联调会-$stamp"
    meetingDate = (Get-Date).ToString("yyyy-MM-dd")
    durationMin = 45
    members = @(
        @{ name = "梁峻豪"; alias = "小梁" },
        @{ name = "王劲松"; alias = "小王" },
        @{ name = "陈晨"; alias = "小陈" }
    )
    rawText = ($rawLines -join "`n")
}
$created = Invoke-Api -Method POST -Path "/api/meetings" -Body $createBody -Token $token -Expected 201
Assert-Equal $created.status "DRAFT" "created status"
$meetingId = $created.id
Write-Host "[5/14] create meeting $meetingId OK"

# 6. list contains created meeting
$list = Invoke-Api -Method GET -Path "/api/meetings?page=1&size=20" -Token $token
$found = @($list.items | Where-Object { $_.id -eq $meetingId })
Assert-Equal $found.Count 1 "created meeting in list"
Write-Host "[6/14] list OK (total=$($list.total))"

# 7. process
$process = Invoke-Api -Method POST -Path "/api/meetings/$meetingId/process" -Token $token -Expected 202
Assert-Equal $process.status "PROCESSING" "process status"
Write-Host "[7/14] process accepted"

# 8. poll progress; if AI finds gaps, answer every mandatory question until READY
$deadline = (Get-Date).AddSeconds(60)
$progress = $null
do {
    $progress = Invoke-Api -Method GET -Path "/api/meetings/$meetingId/progress" -Token $token
    if ($progress.status -eq "READY") { break }
    if ($progress.status -eq "FAILED") { throw "Agent failed: $($progress.errorCode)" }
    if ($progress.status -eq "CLARIFYING") {
        $open = @(Invoke-Api -Method GET -Path "/api/meetings/$meetingId/questions" -Token $token |
            ForEach-Object { $_.items } | Where-Object { $_.status -eq "OPEN" })
        Assert-True ($open.Count -gt 0) "CLARIFYING but no OPEN question"
        foreach ($question in $open) {
            $value = switch ($question.field) {
                "OWNER" { "冒烟负责人" }
                "DEADLINE" { (Get-Date).AddDays(3).ToString("yyyy-MM-dd") }
                "MISSING_ACTION" { "没有" }
                default { "冒烟补充信息" }
            }
            Invoke-Api -Method POST -Path "/api/questions/$($question.id)/answer" `
                -Body @{ answer = $value } -Token $token | Out-Null
        }
    }
    Start-Sleep -Milliseconds 500
} while ((Get-Date) -lt $deadline)
Assert-Equal $progress.status "READY" "meeting READY"
Assert-True ($progress.stage -eq "DONE") "agent stage DONE"
Write-Host "[8/14] progress READY (clarification gate passed)"

# 9. minutes four sections
$minutes = Invoke-Api -Method GET -Path "/api/meetings/$meetingId/minutes" -Token $token
Assert-Equal @($minutes.sections).Count 4 "minutes section count"
foreach ($section in $minutes.sections) {
    Assert-True (@($section.items).Count -ge 1) "section $($section.type) has no items"
}
Write-Host "[9/14] minutes 4 sections OK"

# 10. transcript
$transcript = Invoke-Api -Method GET -Path "/api/meetings/$meetingId/transcript" -Token $token
Assert-True (@($transcript.items).Count -ge 3) "transcript items < 3"
Write-Host "[10/14] transcript OK ($(@($transcript.items).Count) items)"

# 11. actions
$actions = Invoke-Api -Method GET -Path "/api/meetings/$meetingId/actions" -Token $token
Assert-True (@($actions.items).Count -ge 4) "actions < 4"
$target = @($actions.items | Where-Object { $_.confirmable -eq $true -and $_.status -eq "PENDING" } | Select-Object -First 1)
Assert-True ($null -ne $target) "no confirmable PENDING action"
Write-Host "[11/14] actions OK ($(@($actions.items).Count) items)"

# 12. confirm
$confirmed = Invoke-Api -Method PATCH -Path "/api/actions/$($target.id)" -Body @{ action = "CONFIRM" } -Token $token
Assert-Equal $confirmed.status "CONFIRMED" "confirm status"
Write-Host "[12/14] confirm action $($target.id) OK"

# 13. repeat confirm -> 409 ACTION_003
$duplicate = Invoke-Api -Method PATCH -Path "/api/actions/$($target.id)" -Body @{ action = "CONFIRM" } -Token $token -Expected 409
Assert-Equal $duplicate.code "ACTION_003" "repeat confirm code"
Write-Host "[13/14] repeat confirm 409 ACTION_003"

# 14. export markdown
$export = Invoke-Api -Method POST -Path "/api/meetings/$meetingId/export" -Body @{ format = "MARKDOWN" } -Token $token
Assert-True ([string]::IsNullOrWhiteSpace($export.content) -eq $false) "export content is empty"
Assert-True ($export.contentType -like "text/markdown*") "export content type"
Write-Host "[14/14] export OK ($($export.fileName), $($export.content.Length) chars)"

Write-Host ""
Write-Host "SMOKE PASSED: 14/14" -ForegroundColor Green
