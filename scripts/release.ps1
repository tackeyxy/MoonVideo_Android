#requires -Version 7.0
<#
.SYNOPSIS
    构建并发布 MoonVideo 签名 Release 到 GitHub，同时更新 update.json。

.DESCRIPTION
    流程：
      1. 从 app/build.gradle.kts 读取 versionName / versionCode；
      2. 调用 Gradle 构建签名 Release APK 并校验签名、包名、版本；
      3. 复制为 release/MoonVideo-vX.Y.Z.apk 与 release/MoonVideo-latest.apk；
      4. 写入 update.json（含真实 size 与 sha256）；
      5. 提交并推送 main、创建并推送 tag；
      6. 通过 GitHub REST API 创建非 draft / 非 prerelease 的 Release 并上传两个 APK；
      7. 校验 releases/latest、APK 哈希与 update.json。

    凭据：复用本机 git credential manager 中 github.com 的 token（只读内存使用，不落盘、不打印）。
    请先确保 `git ls-remote origin` 可免交互访问仓库。

.EXAMPLE
    pwsh scripts/release.ps1
    pwsh scripts/release.ps1 -SkipBuild
    pwsh scripts/release.ps1 -SkipPush
#>
param(
    [switch]$SkipBuild,
    [switch]$SkipPush,
    [switch]$SkipRelease
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$gradleFile = Get-Content "app/build.gradle.kts" -Raw
$versionName = [regex]::Match($gradleFile, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
$versionCode = [int][regex]::Match($gradleFile, 'versionCode\s*=\s*(\d+)').Groups[1].Value
if (-not $versionName -or $versionCode -le 0) {
    throw "无法从 app/build.gradle.kts 解析 versionName / versionCode"
}
$tag = "v$versionName"
$notesRel = "docs/release-notes/$tag.md"
$notesPath = Join-Path $root $notesRel

function Get-AppProperty {
    param([string]$Name, [string]$EnvName)
    $propsFile = Join-Path $root "moonvideo.properties"
    if (Test-Path $propsFile) {
        $prefix = "^\s*$([regex]::Escape($Name))\s*=\s*"
        $line = Get-Content -LiteralPath $propsFile |
            Where-Object { $_ -match $prefix } | Select-Object -Last 1
        if ($line) {
            $value = ($line -replace $prefix, "").Trim()
            if ($value) { return $value }
        }
    }
    $envValue = [Environment]::GetEnvironmentVariable($EnvName)
    if ($envValue) { return $envValue.Trim() }
    return $null
}

$repo = Get-AppProperty -Name "githubRepo" -EnvName "MOONVIDEO_GITHUB_REPO"
if (-not $repo) {
    $repo = [regex]::Match(
        $gradleFile,
        'configValue\(\s*"githubRepo"[\s\S]*?"([A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)"\s*\)'
    ).Groups[1].Value
}
if (-not $repo -or $repo -notmatch "^[^/]+/[^/]+$") {
    throw "无法确定 GitHub 仓库，请配置 moonvideo.properties 的 githubRepo 或 MOONVIDEO_GITHUB_REPO"
}
$repoUrl = "https://github.com/$repo"

function Resolve-AndroidSdk {
    $candidates = @()
    if ($env:ANDROID_HOME) { $candidates += $env:ANDROID_HOME }
    if ($env:ANDROID_SDK_ROOT) { $candidates += $env:ANDROID_SDK_ROOT }
    $localPropsFile = Join-Path $root "local.properties"
    if (Test-Path $localPropsFile) {
        $line = Get-Content -LiteralPath $localPropsFile |
            Where-Object { $_ -match '^\s*sdk\.dir\s*=' } | Select-Object -Last 1
        if ($line) {
            $sdkPath = ($line -replace '^\s*sdk\.dir\s*=\s*', '').Trim()
            $sdkPath = $sdkPath -replace '\\\\', '\' -replace '\\:', ':'
            $candidates += $sdkPath
        }
    }
    $candidates += "C:\Android\Sdk"
    foreach ($candidate in $candidates) {
        if ($candidate -and (Test-Path (Join-Path $candidate "build-tools"))) {
            return $candidate
        }
    }
    throw "未找到 Android SDK（可通过 ANDROID_HOME / local.properties 配置）"
}

function Get-DirtyFiles {
    $files = @()
    $files += @(& git diff --name-only)
    $files += @(& git diff --cached --name-only)
    $files += @(& git ls-files --others --exclude-standard)
    return @($files | Where-Object { $_ } | Select-Object -Unique)
}

function Push-WithRetry {
    param([string]$Ref, [int]$Attempts = 4)
    for ($i = 1; $i -le $Attempts; $i++) {
        git push origin $Ref 2>&1 | ForEach-Object { Write-Host $_ }
        if ($LASTEXITCODE -eq 0) { return }
        Write-Host "git push $Ref 第 $i 次失败，5 秒后重试..." -ForegroundColor Yellow
        Start-Sleep -Seconds 5
    }
    throw "git push $Ref 失败（已重试 $Attempts 次，请检查网络后重试）"
}

Write-Host "== MoonVideo release $tag (versionCode=$versionCode) ==" -ForegroundColor Cyan
if (-not $SkipPush) {
    $allowedDirty = @("app/build.gradle.kts", "update.json", $notesRel)
    $unexpectedDirty = @(
        Get-DirtyFiles | Where-Object {
            ($_ -replace '\\', '/') -notin $allowedDirty
        }
    )
    if ($unexpectedDirty.Count -gt 0) {
        throw "发布前请先提交非版本文件，脚本只允许自动提交 app/build.gradle.kts、update.json 和 $notesRel：`n$($unexpectedDirty -join "`n")"
    }
} elseif (Get-DirtyFiles) {
    Write-Host "工作区存在未提交改动，-SkipPush 时不会检查或提交。" -ForegroundColor Yellow
}

# ---------- 1. 构建 ----------
if (-not $SkipBuild) {
    Write-Host "-- 构建签名 Release..." -ForegroundColor Cyan
    $gradleLog = Join-Path $env:TEMP "moonvideo-release-gradle-$PID.log"
    & .\gradlew.bat :app:assembleRelease --console=plain 2>&1 |
        Tee-Object -FilePath $gradleLog |
        ForEach-Object { Write-Host $_ }
    $gradleExit = $LASTEXITCODE
    $gradleText = if (Test-Path $gradleLog) {
        Get-Content -LiteralPath $gradleLog -Raw
    } else {
        ""
    }
    Remove-Item -LiteralPath $gradleLog -Force -ErrorAction SilentlyContinue
    # 部分 Windows/PowerShell 环境下 .bat 即使 BUILD SUCCESSFUL 也可能返回非 0，
    # 因此以 Gradle 最终构建结果文本为准，同时仍会校验 APK 版本与签名。
    if ($gradleText -match "BUILD FAILED" -or $gradleText -notmatch "BUILD SUCCESSFUL") {
        throw "Gradle assembleRelease 失败（exit=$gradleExit）"
    }
}
$apkSource = "app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $apkSource)) { throw "未找到构建产物 $apkSource" }

# ---------- 2. 校验 APK ----------
$androidSdk = Resolve-AndroidSdk
$buildTools = Get-ChildItem (Join-Path $androidSdk "build-tools") -Directory -ErrorAction SilentlyContinue |
    Sort-Object Name -Descending | Select-Object -First 1
if (-not $buildTools) { throw "未找到 Android build-tools" }
$apksigner = Join-Path $buildTools.FullName "apksigner.bat"
$aapt2 = Join-Path $buildTools.FullName "aapt2.exe"
$verifyOutput = & $apksigner verify --verbose --print-certs $apkSource 2>&1 | Out-String
# 注意：本机 build-tools 的 apksigner.bat 即使校验通过也可能返回非 0，因此以输出内容为准。
if ($verifyOutput -notmatch "Verifies" -or $verifyOutput -match "DOES NOT VERIFY") {
    throw "APK 签名校验失败:`n$verifyOutput"
}
$certLine = ($verifyOutput -split "`n" | Where-Object { $_ -match "Signer #1 certificate SHA-256 digest" } | Select-Object -First 1).Trim()
$badging = & $aapt2 dump badging $apkSource | Select-Object -First 1
if ($badging -notmatch "versionCode='$versionCode'" -or $badging -notmatch "versionName='$([regex]::Escape($versionName))'") {
    throw "APK 版本与 Gradle 配置不一致：$badging"
}
Write-Host "签名: $certLine" -ForegroundColor DarkGray

# ---------- 3. 复制产物 ----------
$releaseDir = Join-Path $root "release"
New-Item -ItemType Directory -Force -Path $releaseDir | Out-Null
$versionedApk = Join-Path $releaseDir "MoonVideo-$tag.apk"
$latestApk = Join-Path $releaseDir "MoonVideo-latest.apk"
Copy-Item $apkSource $versionedApk -Force
Copy-Item $apkSource $latestApk -Force
$size = (Get-Item $versionedApk).Length
$sha256 = (Get-FileHash $versionedApk -Algorithm SHA256).Hash.ToLowerInvariant()
Write-Host "APK: $size bytes, sha256=$sha256" -ForegroundColor Green

# ---------- 4. update.json ----------
if (Test-Path $notesPath) {
    $notes = (Get-Content $notesPath -Raw).Trim()
} else {
    $existing = Get-Content "update.json" -Raw | ConvertFrom-Json
    $notes = $existing.notes
}
$manifest = [ordered]@{
    versionName  = $versionName
    versionCode  = $versionCode
    notes        = $notes
    downloadUrl  = "$repoUrl/releases/download/$tag/MoonVideo-$tag.apk"
    size         = $size
    sha256       = $sha256
}
$manifestJson = $manifest | ConvertTo-Json -Depth 5
[System.IO.File]::WriteAllText(
    (Join-Path $root "update.json"),
    $manifestJson + "`n",
    [System.Text.UTF8Encoding]::new($false)
)
Write-Host "已写入 update.json" -ForegroundColor Green

# ---------- 5. 提交并推送 ----------
if (-not $SkipPush) {
    $filesToStage = @("app/build.gradle.kts", "update.json")
    if (Test-Path $notesPath) { $filesToStage += $notesRel }
    foreach ($file in $filesToStage) {
        git add -- $file
        if ($LASTEXITCODE -ne 0) { throw "git add 失败" }
    }
    & git diff --cached --quiet
    $hasStagedChanges = ($LASTEXITCODE -ne 0)
    if ($hasStagedChanges) {
        git commit -m "release: MoonVideo $tag"
        if ($LASTEXITCODE -ne 0) { throw "git commit 失败" }
    } else {
        Write-Host "没有需要提交的版本文件改动。" -ForegroundColor DarkGray
    }
    Push-WithRetry -Ref "main"
    $existingTag = git tag --list $tag
    if (-not $existingTag) {
        git tag -a $tag -m "MoonVideo $tag"
    }
    Push-WithRetry -Ref "refs/tags/$tag"
    Write-Host "已推送 main 与 $tag" -ForegroundColor Green
}

# ---------- 6. GitHub Release ----------
if ($SkipRelease) {
    Write-Host "已跳过 GitHub Release 创建（-SkipRelease）。" -ForegroundColor Yellow
    exit 0
}

$env:GIT_TERMINAL_PROMPT = "0"
$credentialLines = "protocol=https`nhost=github.com`n`n" | git credential fill 2>$null
$passwordLine = $credentialLines | Where-Object { $_ -like "password=*" } | Select-Object -First 1
if (-not $passwordLine) {
    throw "未从 git credential 获取到 GitHub Token；请先登录 git 凭据或改用 gh CLI。"
}
$token = $passwordLine.Substring("password=".Length)
$headers = @{
    Authorization          = "Bearer $token"
    Accept                 = "application/vnd.github+json"
    "X-GitHub-Api-Version" = "2022-11-28"
    "User-Agent"           = "MoonVideo-Release"
}

$existingRelease = $null
try {
    $existingRelease = Invoke-RestMethod -Uri "https://api.github.com/repos/$repo/releases/tags/$tag" -Headers $headers -TimeoutSec 30
} catch {
    $existingRelease = $null
}
if ($existingRelease) {
    Write-Host "Release $tag 已存在，跳过创建，仅核对资产。" -ForegroundColor Yellow
    $release = $existingRelease
} else {
    $body = @{
        tag_name         = $tag
        target_commitish = "main"
        name             = "MoonVideo $tag"
        body             = $notes
        draft            = $false
        prerelease       = $false
    } | ConvertTo-Json -Depth 6
    $release = Invoke-RestMethod -Method Post -Uri "https://api.github.com/repos/$repo/releases" `
        -Headers $headers -ContentType "application/json; charset=utf-8" `
        -Body ([System.Text.Encoding]::UTF8.GetBytes($body)) -TimeoutSec 60
    Write-Host "已创建 Release $tag (id=$($release.id))" -ForegroundColor Green
}

$uploadBase = ($release.upload_url -replace "\{\?name,label\}", "")
foreach ($asset in @(
    @{ Path = $versionedApk; Name = "MoonVideo-$tag.apk" },
    @{ Path = $latestApk; Name = "MoonVideo-latest.apk" }
)) {
    $existingAsset = $release.assets | Where-Object { $_.name -eq $asset.Name } | Select-Object -First 1
    if ($existingAsset -and $existingAsset.size -eq $size) {
        Write-Host "资产 $($asset.Name) 已存在且大小一致，跳过上传。" -ForegroundColor Yellow
        continue
    }
    if ($existingAsset) {
        Invoke-RestMethod -Method Delete -Uri "https://api.github.com/repos/$repo/releases/assets/$($existingAsset.id)" -Headers $headers -TimeoutSec 30
    }
    # 注意花括号：PowerShell 会把 "$uploadBase?name" 整体当成变量名，导致 URL 变成 "=..."。
    $uploadUrl = "${uploadBase}?name=$([uri]::EscapeDataString($asset.Name))"
    Invoke-RestMethod -Method Post -Uri $uploadUrl -Headers $headers `
        -ContentType "application/vnd.android.package-archive" -InFile $asset.Path -TimeoutSec 600 | Out-Null
    Write-Host "已上传 $($asset.Name)" -ForegroundColor Green
}

# ---------- 7. 校验 ----------
$remoteHash = (Get-FileHash $versionedApk -Algorithm SHA256).Hash.ToLowerInvariant()
$latest = $null
for ($i = 1; $i -le 8; $i++) {
    Start-Sleep -Seconds 4
    try {
        $latest = Invoke-RestMethod -Uri "https://api.github.com/repos/$repo/releases/latest" -Headers $headers -TimeoutSec 30
        if ($latest.tag_name -eq $tag -and ($latest.assets | Where-Object { $_.name -eq "MoonVideo-$tag.apk" })) { break }
        Write-Host "等待 releases/latest 更新（当前 $($latest.tag_name)）..." -ForegroundColor DarkGray
    } catch {
        Write-Host "等待 releases/latest 可访问（$($_.Exception.Message)）..." -ForegroundColor DarkGray
    }
}
if (-not $latest -or $latest.tag_name -ne $tag) {
    throw "releases/latest 仍指向 $($latest.tag_name)，期望 $tag"
}
if (($latest.assets | Where-Object { $_.name -like "*.apk" }).Count -lt 2) {
    throw "Release 资产不完整"
}
Write-Host "GitHub latest=$($latest.tag_name)，资产：$(($latest.assets | ForEach-Object { $_.name }) -join ', ')" -ForegroundColor Green

$tmp = Join-Path $env:TEMP "MoonVideo-$tag-verify.apk"
Invoke-WebRequest -Uri "$repoUrl/releases/download/$tag/MoonVideo-$tag.apk" -OutFile $tmp -TimeoutSec 300
$downloadHash = (Get-FileHash $tmp -Algorithm SHA256).Hash.ToLowerInvariant()
Remove-Item $tmp -Force
if ($downloadHash -ne $remoteHash) { throw "Downloaded APK hash mismatch: $downloadHash != $remoteHash" }

# update.json 以 GitHub API contents 为准（无 CDN 缓存），raw / 镜像可能短暂返回旧版本。
$remoteManifest = $null
try {
    $contents = Invoke-RestMethod -Uri "https://api.github.com/repos/$repo/contents/update.json?ref=main" -Headers $headers -TimeoutSec 30
    $decoded = [System.Text.Encoding]::UTF8.GetString([Convert]::FromBase64String(($contents.content -replace "\s", "")))
    $remoteManifest = $decoded | ConvertFrom-Json
} catch {
    Write-Host "contents API 校验失败，改用 raw 重试：$($_.Exception.Message)" -ForegroundColor Yellow
}
if (-not $remoteManifest -or $remoteManifest.versionName -ne $versionName -or $remoteManifest.sha256 -ne $sha256) {
    $raw = "https://raw.githubusercontent.com/$repo/main/update.json"
    for ($i = 1; $i -le 8; $i++) {
        foreach ($url in @("https://gh-proxy.com/$raw", "https://ghfast.top/$raw", "$raw`?cb=$([DateTimeOffset]::UtcNow.ToUnixTimeSeconds())")) {
            try {
                $content = (Invoke-WebRequest -Uri $url -TimeoutSec 20).Content
                $candidate = $content | ConvertFrom-Json
                if ($candidate.versionName -eq $versionName -and $candidate.sha256 -eq $sha256) {
                    $remoteManifest = $candidate
                    break
                }
            } catch { }
        }
        if ($remoteManifest -and $remoteManifest.versionName -eq $versionName -and $remoteManifest.sha256 -eq $sha256) { break }
        Start-Sleep -Seconds 5
    }
}
if (-not $remoteManifest -or $remoteManifest.versionName -ne $versionName -or $remoteManifest.sha256 -ne $sha256) {
    throw "远端 update.json 与本地不一致（可能 CDN 尚未刷新，请稍后重试校验）：$($remoteManifest | ConvertTo-Json -Compress)"
}
Write-Host "校验通过：Release、APK 哈希、update.json 一致。" -ForegroundColor Green
Write-Host "发布地址：$repoUrl/releases/tag/$tag" -ForegroundColor Cyan
