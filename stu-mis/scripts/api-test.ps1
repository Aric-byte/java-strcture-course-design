# ============================================================
#  学生信息管理 MIS 系统 —— RESTful 接口冒烟测试脚本
#  用途：覆盖正常功能、参数校验、异常场景、分页边界、排序白名单、
#        导出与班级维护，生成 docs/api-test-report.md 作为实验报告的测试记录。
#  依赖：curl.exe（Windows 10+ 自带）、已启动的 Tomcat 9
#  用法：pwsh -File scripts/api-test.ps1
# ============================================================
param(
    [string]$BaseUrl = "http://127.0.0.1:8080/stu-mis"
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$docDir = Join-Path $root "docs"
$bodyDir = Join-Path $env:TEMP "stu-mis-api"
New-Item -ItemType Directory -Force -Path $docDir, $bodyDir | Out-Null

$cookie = Join-Path $bodyDir "cookies.txt"
Remove-Item $cookie -Force -ErrorAction SilentlyContinue

$script:rows = New-Object System.Collections.Generic.List[string]
$script:pass = 0
$script:fail = 0

function Write-Json([string]$path, [string]$content) {
    [IO.File]::WriteAllText($path, $content, (New-Object Text.UTF8Encoding($false)))
}

function Invoke-Case {
    param(
        [string]$No,
        [string]$Title,
        [string]$Method,
        [string]$Path,
        [string]$JsonBody,     # 直接给 JSON 文本；传 $null 表示无请求体
        [int]$Expect,
        [switch]$NoAuth
    )
    $bodyFile = Join-Path $bodyDir "req.json"
    $respFile = Join-Path $bodyDir "resp.json"
    if ($JsonBody) { Write-Json $bodyFile $JsonBody }

    $curlArgs = @("-sS", "-o", $respFile, "-w", "%{http_code}", "-X", $Method)
    if (-not $NoAuth) { $curlArgs += @("-b", $cookie, "-c", $cookie) }
    if ($JsonBody) { $curlArgs += @("-H", "Content-Type: application/json", "--data-binary", "@$bodyFile") }
    $curlArgs += "$BaseUrl$Path"

    $code = (& curl.exe @curlArgs) -join ""
    $resp = if (Test-Path $respFile) { Get-Content $respFile -Raw -Encoding UTF8 } else { "" }
    $script:lastBody = $resp
    $resp = ($resp -replace "\r?\n", " ")
    if ($resp.Length -gt 260) { $resp = $resp.Substring(0, 260) + " …" }

    $ok = ($code -eq "$Expect")
    if ($ok) { $script:pass++ } else { $script:fail++ }
    $flag = if ($ok) { "PASS" } else { "FAIL" }
    $script:rows.Add("| $No | $Title | ``$Method $Path`` | $Expect | $code | $flag | ``$resp`` |")
    Write-Host ("[{0}] {1,-4} {2} {3} -> {4} (期望 {5})" -f $flag, $No, $Method, $Path, $code, $Expect)
}

# ---------------- 0. 未登录访问，验证拦截器 ----------------
Invoke-Case "0" "未登录访问列表（拦截器 401）" "GET" "/students" $null 401 -NoAuth

# ---------------- 1. 登录 ----------------
Invoke-Case "1" "登录成功" "POST" "/login" '{"username":"admin","password":"123456"}' 200
Invoke-Case "2" "登录失败（密码错误）" "POST" "/login" '{"username":"admin","password":"000000"}' 401

# ---------------- 2. 查询 ----------------
Invoke-Case "3" "单条查询（存在）" "GET" "/students/1" $null 200
Invoke-Case "4" "单条查询（不存在 → 404）" "GET" "/students/99999" $null 404
Invoke-Case "5" "分页查询第 1 页 size=5" "GET" "/students?page=1&size=5" $null 200
Invoke-Case "6" "分页查询末页（第 3 页）" "GET" "/students?page=3&size=5" $null 200
Invoke-Case "7" "分页超尾页（第 99 页，空列表）" "GET" "/students?page=99&size=5" $null 200
Invoke-Case "8" "分页边界：page=0 → 400" "GET" "/students?page=0&size=5" $null 400
Invoke-Case "9" "分页边界：size=0 → 400" "GET" "/students?page=1&size=0" $null 400
Invoke-Case "10" "分页边界：size=-1 → 400" "GET" "/students?page=1&size=-1" $null 400
Invoke-Case "11" "分页边界：size=9999 超上限 → 400" "GET" "/students?page=1&size=9999" $null 400
Invoke-Case "12" "多条件：姓名模糊 + 班级" "GET" "/students?name=%E5%BC%A0&classId=1&page=1&size=5" $null 200
Invoke-Case "13" "多条件：性别 + 成绩区间" "GET" "/students?gender=%E5%A5%B3&minScore=85&maxScore=100&page=1&size=10" $null 200

# ---------------- 3. 排序白名单 ----------------
Invoke-Case "14" "排序：按成绩降序（score_desc）" "GET" "/students?orderBy=score_desc&page=1&size=5" $null 200
Invoke-Case "15" "排序：按入学时间升序（enrollmentDate_asc）" "GET" "/students?orderBy=enrollmentDate_asc&page=1&size=5" $null 200
Invoke-Case "16" "排序：非法字段（注入串）→ 400" "GET" "/students?orderBy=student_id%3Bdrop%20table%20student" $null 400

# ---------------- 4. 新增 ----------------
Invoke-Case "17" "新增学生（正常）" "POST" "/students" '{"studentName":"接口测试甲","gender":"男","classId":1,"major":"软件工程","score":95.00,"enrollmentDate":"2026-09-01","status":1}' 200

# 取第 17 步新增记录的主键：新增接口返回 data=studentId，避免脚本硬编码 id
$newId = 0
try { $newId = [int](($script:lastBody | ConvertFrom-Json).data) } catch { $newId = 0 }
if ($newId -le 0) { Write-Host "WARN: 未取到新增主键，回退为 100"; $newId = 100 }
Write-Host "   ↳ 新增记录主键 studentId = $newId"

Invoke-Case "18" "新增学生（同班级重名 → 业务异常 400）" "POST" "/students" '{"studentName":"接口测试甲","gender":"男","classId":1,"major":"软件工程","score":95.00,"enrollmentDate":"2026-09-01","status":1}' 400
Invoke-Case "19" "新增学生（姓名为空 → 参数校验 400）" "POST" "/students" '{"studentName":"","classId":1,"score":90,"enrollmentDate":"2026-09-01"}' 400
Invoke-Case "20" "新增学生（成绩为负 → 参数校验 400）" "POST" "/students" '{"studentName":"接口测试乙","classId":1,"score":-1}' 400
Invoke-Case "21" "新增学生（成绩超出 DECIMAL(10,2) 上限 → 400）" "POST" "/students" '{"studentName":"接口测试丙","classId":1,"score":999999999.99}' 400
Invoke-Case "22" "新增学生（姓名 51 字，超出 @Size(max=50) → 400）" "POST" "/students" '{"studentName":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA","classId":1,"score":90}' 400
Invoke-Case "23" "新增学生（JSON 语法错误 → 400）" "POST" "/students" '{"studentName":}' 400

# ---------------- 5. 修改 ----------------
Invoke-Case "24" "修改学生（正常）" "PUT" "/students" '{"studentId":1,"studentName":"张一","gender":"女","classId":1,"major":"人工智能","score":96.00,"enrollmentDate":"2023-09-01","status":1}' 200
Invoke-Case "25" "修改学生（学号不存在 → 404）" "PUT" "/students" '{"studentId":99999,"studentName":"查无此人","classId":1,"score":60}' 404
Invoke-Case "26" "修改学生（缺少 studentId → 400）" "PUT" "/students" '{"studentName":"无学号","classId":1,"score":60}' 400

# ---------------- 6. 删除 ----------------
Invoke-Case "27" "单条删除（删除第 17 步新增的记录）" "DELETE" "/students/$newId" $null 200
Invoke-Case "28" "单条删除（不存在 → 404）" "DELETE" "/students/99999" $null 404
Invoke-Case "29" "批量删除（空数组 → 400）" "DELETE" "/students" "[]" 400
Invoke-Case "30" "批量删除（ID 全部不存在 → 404）" "DELETE" "/students" '[99998,99999]' 404

# 批量删除正常路径：先造两条，再一起删
$bulkA = Join-Path $bodyDir "bulkA.json"
$bulkB = Join-Path $bodyDir "bulkB.json"
Write-Json $bulkA '{"studentName":"批量删A","classId":2,"major":"软件工程","score":70,"enrollmentDate":"2026-09-01","status":1}'
Write-Json $bulkB '{"studentName":"批量删B","classId":2,"major":"软件工程","score":71,"enrollmentDate":"2026-09-01","status":1}'
& curl.exe -sS -b $cookie -H "Content-Type: application/json" --data-binary "@$bulkA" "$BaseUrl/students" | Out-Null
& curl.exe -sS -b $cookie -H "Content-Type: application/json" --data-binary "@$bulkB" "$BaseUrl/students" | Out-Null
$pageResp = & curl.exe -sS -b $cookie "$BaseUrl/students?name=%E6%89%B9%E9%87%8F%E5%88%A0&page=1&size=10"
$ids = (($pageResp | ConvertFrom-Json).data.records | ForEach-Object { $_.studentId }) -join ","
if (-not $ids) { $ids = "99998,99999" }
Invoke-Case "31" "批量删除（正常，删除刚造的两条）" "DELETE" "/students" "[$ids]" 200

# ---------------- 7. 导出 ----------------
$csvFile = Join-Path $bodyDir "students.csv"
$csvCode = (& curl.exe -sS -o $csvFile -w "%{http_code}" -b $cookie "$BaseUrl/students/export?classId=1")
$csvHead = if (Test-Path $csvFile) { [IO.File]::ReadAllBytes($csvFile)[0..2] -join "," } else { "" }
$csvText = if (Test-Path $csvFile) { Get-Content $csvFile -Raw -Encoding UTF8 } else { "" }
$hasBom = ($csvHead -eq "239,187,191")
$lineCount = ($csvText -split "`r`n" | Where-Object { $_ -ne "" }).Count
$ok = ($csvCode -eq "200" -and $hasBom -and $lineCount -ge 2)
if ($ok) { $script:pass++ } else { $script:fail++ }
$flag = if ($ok) { "PASS" } else { "FAIL" }
$script:rows.Add("| 32 | 导出 CSV（检查 BOM 与行数） | ``GET /students/export?classId=1`` | 200+BOM | $csvCode | $flag | ``BOM=$hasBom, 行数=$lineCount`` |")
Write-Host ("[{0}] 32  导出 CSV -> {1} (BOM={2}, 行数={3})" -f $flag, $csvCode, $hasBom, $lineCount)

# ---------------- 8. 班级维护 ----------------
Invoke-Case "33" "班级列表 + 在读学生数统计" "GET" "/classes" $null 200
Invoke-Case "34" "新增班级（正常）" "POST" "/classes" '{"className":"接口测试班","teacherName":"测试老师","deptName":"计算机学院","createTime":"2026-09-01"}' 200
Invoke-Case "35" "新增班级（重名 → 400）" "POST" "/classes" '{"className":"接口测试班","teacherName":"测试老师"}' 400
Invoke-Case "36" "删除有学生的班级 → 400（引用检查）" "DELETE" "/classes/1" $null 400
Invoke-Case "37" "请求方法不支持（POST /students/1 → 405）" "POST" "/students/1" '{}' 405

# ---------------- 输出报告 ----------------
$md = @()
$md += "# 学生信息管理 MIS 系统 接口测试记录"
$md += ""
$md += "- 测试时间：" + (Get-Date -Format "yyyy-MM-dd HH:mm:ss")
$md += "- 被测地址：$BaseUrl"
$md += "- 测试工具：curl.exe + scripts/api-test.ps1（等价于 ApiFox 用例集）"
$md += "- 用例总数：$($script:pass + $script:fail)，通过：$($script:pass)，失败：$($script:fail)"
$md += ""
$md += "| 序号 | 用例说明 | 请求 | 期望 | 实际 | 结果 | 响应摘要 |"
$md += "| --- | --- | --- | --- | --- | --- | --- |"
$md += $script:rows
$outFile = Join-Path $docDir "api-test-report.md"
[IO.File]::WriteAllLines($outFile, $md, (New-Object Text.UTF8Encoding($false)))
Write-Host ""
Write-Host "报告已生成：$outFile"
Write-Host ("通过 {0} / 失败 {1}" -f $script:pass, $script:fail)
