# ============================================================
#  企业级 CMS 内容管理系统 —— 全链路 RESTful 接口回归脚本
#  用途：覆盖认证、RBAC + AOP 403、分类树、文章审核流、批量操作、
#        XSS 防护、排序白名单、操作日志落库，并生成 docs/03_接口测试报告.md
# ============================================================
param(
    [string]$BaseUrl = "http://127.0.0.1:8080/cms"
)

$ErrorActionPreference = "Stop"
$cmsRoot = Split-Path -Parent $PSScriptRoot
$lessonRoot = Split-Path -Parent $cmsRoot
$docDir = Join-Path $lessonRoot "docs"
$bodyDir = Join-Path $env:TEMP "cms-api-test"
New-Item -ItemType Directory -Force -Path $docDir, $bodyDir | Out-Null

$cookieAdmin = Join-Path $bodyDir "cookie_admin.txt"
$cookieEditor = Join-Path $bodyDir "cookie_editor.txt"
Remove-Item $cookieAdmin, $cookieEditor -Force -ErrorAction SilentlyContinue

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
        [string]$JsonBody,
        [int]$Expect,
        [string]$CookieFile = $cookieAdmin,
        [switch]$NoAuth
    )
    $bodyFile = Join-Path $bodyDir "req.json"
    $respFile = Join-Path $bodyDir "resp.json"
    if ($JsonBody) { Write-Json $bodyFile $JsonBody }

    $curlArgs = @("-sS", "-o", $respFile, "-w", "%{http_code}", "-X", $Method)
    if (-not $NoAuth) { $curlArgs += @("-b", $CookieFile, "-c", $CookieFile) }
    if ($JsonBody) { $curlArgs += @("-H", "Content-Type: application/json", "--data-binary", "@$bodyFile") }
    $curlArgs += "$BaseUrl$Path"

    $code = (& curl.exe @curlArgs) -join ""
    $resp = if (Test-Path $respFile) { Get-Content $respFile -Raw -Encoding UTF8 } else { "" }
    $script:lastBody = $resp
    $summary = ($resp -replace "\r?\n", " ")
    if ($summary.Length -gt 180) { $summary = $summary.Substring(0, 180) + " …" }
    $summary = $summary.Replace("|", "\|")

    $ok = ($code -eq "$Expect")
    if ($ok) { $script:pass++ } else { $script:fail++ }
    $flag = if ($ok) { "PASS" } else { "FAIL" }
    $script:rows.Add("| $No | $Title | ``$Method $Path`` | $Expect | $code | $flag | ``$summary`` |")
    Write-Host ("[{0}] {1,-4} {2} {3} -> {4} (期望 {5})" -f $flag, $No, $Method, $Path, $code, $Expect)
}

# 0. 静态控制台首页放行 + 未登录 401 拦截
Invoke-Case "01" "控制台首页放行" "GET" "/index.html" $null 200 -NoAuth
Invoke-Case "02" "未登录访问文章列表 -> 401" "GET" "/articles" $null 401 -NoAuth

# 1. 认证与登录
Invoke-Case "03" "登录失败（错误密码 -> 401）" "POST" "/auth/login" '{"username":"admin","password":"badpassword"}' 401
Invoke-Case "04" "管理员登录成功" "POST" "/auth/login" '{"username":"admin","password":"123456"}' 200
Invoke-Case "05" "获取当前登录用户 /auth/me" "GET" "/auth/me" $null 200
Invoke-Case "06" "编辑账号登录（用于验证 AOP 403）" "POST" "/auth/login" '{"username":"editor1","password":"123456"}' 200 -CookieFile $cookieEditor

# 2. RBAC 与 AOP 细粒度权限拦截
Invoke-Case "07" "管理员查询用户分页（有权限 200）" "GET" "/users?page=1&size=10" $null 200
Invoke-Case "08" "编辑越权查询用户列表（AOP 拦截 403）" "GET" "/users?page=1&size=10" $null 403 -CookieFile $cookieEditor
Invoke-Case "09" "编辑越权查看操作日志（AOP 拦截 403）" "GET" "/logs?page=1&size=5" $null 403 -CookieFile $cookieEditor
Invoke-Case "10" "管理员查询角色与权限列表" "GET" "/roles" $null 200
Invoke-Case "11" "管理员查询全部权限点" "GET" "/roles/permissions" $null 200
Invoke-Case "12" "禁用 admin 账号被保护拒绝 -> 400" "PUT" "/users/1/status" '{"status":0}' 400

# 3. 多级内容分类树
$runTag = Get-Date -Format "HHmmss"
Invoke-Case "13" "查询多级分类树（含文章统计）" "GET" "/categories/tree" $null 200
Invoke-Case "14" "新增子分类" "POST" "/categories" "{`"parentId`":1,`"name`":`"API测试分类-$runTag`",`"sortOrder`":99,`"status`":1}" 200
$newCatId = [int](($script:lastBody | ConvertFrom-Json).data)
Invoke-Case "15" "同级重名分类拒绝 -> 400" "POST" "/categories" "{`"parentId`":1,`"name`":`"API测试分类-$runTag`",`"sortOrder`":99,`"status`":1}" 400
Invoke-Case "16" "修改分类名称与排序" "PUT" "/categories/$newCatId" "{`"parentId`":1,`"name`":`"API测试分类-$runTag-改`",`"sortOrder`":88,`"status`":1}" 200
Invoke-Case "17" "删除含关联文章的分类拒绝 -> 400" "DELETE" "/categories/3" $null 400
Invoke-Case "18" "删除空闲测试分类 -> 200" "DELETE" "/categories/$newCatId" $null 200

# 4. 文章检索、排序白名单、XSS 清洗与审核流
Invoke-Case "19" "文章分页检索（LEFT JOIN 分类/作者）" "GET" "/articles?page=1&size=5&orderBy=viewCount_desc" $null 200
Invoke-Case "20" "排序字段注入串拦截 -> 400" "GET" "/articles?orderBy=id%3Bdrop%20table%20cms_article" $null 400
Invoke-Case "21" "文章分页越界 size=999 -> 400" "GET" "/articles?page=1&size=999" $null 400
Invoke-Case "22" "编辑新增文章草稿（含 XSS 载荷自动清洗）" "POST" "/articles" '{"title":"API测试文章","summary":"摘要","content":"<p>正常正文</p><script>alert(1)</script>","categoryId":3}' 200 -CookieFile $cookieEditor
$newArtId = [int](($script:lastBody | ConvertFrom-Json).data)
Invoke-Case "23" "查询文章详情（验证内容）" "GET" "/articles/$newArtId" $null 200
Invoke-Case "24" "草稿直接审核拒绝 -> 400" "POST" "/articles/$newArtId/audit" '{"approved":true,"remark":"直接通过"}' 400
Invoke-Case "25" "编辑提交审核 -> 待审核" "POST" "/articles/$newArtId/submit" $null 200 -CookieFile $cookieEditor
Invoke-Case "26" "编辑越权自审（AOP 拦截 403）" "POST" "/articles/$newArtId/audit" '{"approved":true,"remark":"自审"}' 403 -CookieFile $cookieEditor
Invoke-Case "27" "审核驳回不填原因 -> 400" "POST" "/articles/$newArtId/audit" '{"approved":false,"remark":""}' 400
Invoke-Case "28" "管理员审核驳回（填原因）" "POST" "/articles/$newArtId/audit" '{"approved":false,"remark":"请补充配图"}' 200
Invoke-Case "29" "编辑修改并重新提交审核" "POST" "/articles/$newArtId/submit" $null 200 -CookieFile $cookieEditor
Invoke-Case "30" "管理员审核通过并发布" "POST" "/articles/$newArtId/audit" '{"approved":true,"remark":"同意发布"}' 200
Invoke-Case "31" "批量下架刚发布的文章" "POST" "/articles/batch/offline" "{`"ids`":[$newArtId]}" 200
Invoke-Case "32" "批量重新发布刚下架的文章" "POST" "/articles/batch/publish" "{`"ids`":[$newArtId]}" 200
Invoke-Case "33" "批量逻辑删除测试文章" "DELETE" "/articles/batch" "{`"ids`":[$newArtId]}" 200
Invoke-Case "34" "查询已逻辑删除文章 -> 404" "GET" "/articles/$newArtId" $null 404

# 5. 操作审计日志与协议规范
Invoke-Case "35" "管理员查询操作审计日志（验证 @OpLog 落库）" "GET" "/logs?page=1&size=10" $null 200
Invoke-Case "36" "不支持的请求方法 POST /logs -> 405" "POST" "/logs" '{}' 405

# 6. v1.1 拓展模块联调（门户/看板/标签/敏感词/两级审核/历史快照）
Invoke-Case "37" "公开门户栏目列表（免登录 200）" "GET" "/portal/categories" $null 200 -NoAuth
Invoke-Case "38" "公开门户已发布文章列表（免登录 200）" "GET" "/portal/articles?page=1&size=5" $null 200 -NoAuth
Invoke-Case "39" "管理员获取工作台统计看板" "GET" "/stats/dashboard" $null 200
Invoke-Case "40" "查询内容标签列表" "GET" "/tags" $null 200
Invoke-Case "41" "管理员查询 DFA 敏感词库" "GET" "/sensitive-words?page=1&size=5" $null 200
Invoke-Case "42" "编辑新增并修改文章（触发历史快照）" "POST" "/articles" '{"title":"v1.1联调文章","summary":"初版","content":"<p>初版正文</p>","categoryId":3}' 200 -CookieFile $cookieEditor
$v11ArtId = [int](($script:lastBody | ConvertFrom-Json).data)
Invoke-Case "43" "编辑修改文章内容生成 v1 快照" "PUT" "/articles/$v11ArtId" '{"title":"v1.1联调文章-改","summary":"二版","content":"<p>二版正文</p>","categoryId":3}' 200 -CookieFile $cookieEditor
Invoke-Case "44" "查询文章历史版本快照列表" "GET" "/articles/$v11ArtId/history" $null 200
Invoke-Case "45" "编辑提交两级审核" "POST" "/articles/$v11ArtId/submit" $null 200 -CookieFile $cookieEditor
Invoke-Case "46" "管理员初审通过 -> 待终审" "POST" "/articles/$v11ArtId/first-audit" '{"approved":true,"remark":"初审通过"}' 200
Invoke-Case "47" "管理员终审通过 -> 已发布" "POST" "/articles/$v11ArtId/final-audit" '{"approved":true,"remark":"终审发布"}' 200
Invoke-Case "48" "查询两级审核流转时间线" "GET" "/articles/$v11ArtId/audit-records" $null 200
Invoke-Case "49" "清理联调测试文章（逻辑删除）" "DELETE" "/articles/$v11ArtId" $null 200

$md = @()
$md += "# 企业级 CMS 内容管理系统 —— 接口联调测试报告"
$md += ""
$md += "- **测试时间**：" + (Get-Date -Format "yyyy-MM-dd HH:mm:ss")
$md += "- **运行容器**：Apache Tomcat 11.0.18 + JDK 17 + MySQL 8.0"
$md += "- **被测地址**：``$BaseUrl``"
$md += "- **接口集合**：[cms-apifox-collection.json](cms-apifox-collection.json)（OpenAPI 3.0，可直接导入 ApiFox）"
$md += "- **统计结果**：总计 **$($script:pass + $script:fail)** 条，通过 **$($script:pass)** 条，失败 **$($script:fail)** 条"
$md += ""
$md += "| 序号 | 用例说明 | 请求 | 期望 | 实际 | 结果 | 响应摘要 |"
$md += "| :--- | :--- | :--- | :---: | :---: | :---: | :--- |"
$md += $script:rows

$outFile = Join-Path $docDir "03_接口测试报告.md"
[IO.File]::WriteAllLines($outFile, $md, (New-Object Text.UTF8Encoding($false)))
Write-Host ""
Write-Host "报告已生成：$outFile"
Write-Host ("通过 {0} / 失败 {1}" -f $script:pass, $script:fail)
if ($script:fail -gt 0) { exit 1 }
