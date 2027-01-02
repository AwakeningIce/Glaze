param(
    [string]$SourceRoot = (Join-Path $PSScriptRoot "..\..\StarPause\resources"),
    [string]$TargetRoot = (Join-Path $PSScriptRoot "..\app\src\main\assets\starpause_pack"),
    [switch]$VerifyOnly
)

$ErrorActionPreference = "Stop"

$src = [System.IO.Path]::GetFullPath($SourceRoot)
$dst = [System.IO.Path]::GetFullPath($TargetRoot)

if (-not (Test-Path $src)) {
    throw "未找到源资产目录：$src"
}

Write-Host "源目录：$src"
Write-Host "目标目录：$dst"
if ($VerifyOnly) {
    Write-Host "模式：仅校验 (-VerifyOnly)"
}

$script:copiedCount = 0
$script:skippedCount = 0
$script:missingCount = 0
$groupStats = [ordered]@{}

function Add-GroupStat([string]$group, [int64]$bytes) {
    if (-not $groupStats.Contains($group)) {
        $groupStats[$group] = @{ files = 0; bytes = [int64]0 }
    }
    $groupStats[$group].files += 1
    $groupStats[$group].bytes += $bytes
}

function Sync-File([string]$group, [string]$fromFile, [string]$toFile) {
    if (-not (Test-Path -LiteralPath $fromFile -PathType Leaf)) {
        Write-Warning "缺少源文件：$fromFile"
        $script:missingCount += 1
        return
    }
    $srcInfo = Get-Item -LiteralPath $fromFile
    Add-GroupStat $group $srcInfo.Length
    if ($VerifyOnly) {
        if (-not (Test-Path -LiteralPath $toFile -PathType Leaf)) {
            $script:missingCount += 1
        } else {
            $dstInfo = Get-Item -LiteralPath $toFile
            if ($dstInfo.Length -ne $srcInfo.Length) {
                $script:missingCount += 1
            } else {
                $script:skippedCount += 1
            }
        }
        return
    }
    $parent = Split-Path -Parent $toFile
    if (-not (Test-Path -LiteralPath $parent)) {
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
    }
    if (Test-Path -LiteralPath $toFile -PathType Leaf) {
        $dstInfo = Get-Item -LiteralPath $toFile
        if ($dstInfo.Length -eq $srcInfo.Length -and $dstInfo.LastWriteTimeUtc -eq $srcInfo.LastWriteTimeUtc) {
            $script:skippedCount += 1
            return
        }
    }
    Copy-Item -LiteralPath $fromFile -Destination $toFile -Force
    $script:copiedCount += 1
}

function Sync-Dir([string]$group, [string]$fromDir, [string]$toDir, [string[]]$includeExt = @()) {
    if (-not (Test-Path -LiteralPath $fromDir -PathType Container)) {
        Write-Warning "缺少源目录：$fromDir"
        return
    }
    $baseLen = $fromDir.TrimEnd('\', '/').Length + 1
    Get-ChildItem -LiteralPath $fromDir -Recurse -File | ForEach-Object {
        if ($includeExt.Count -gt 0 -and ($includeExt -notcontains $_.Extension.ToLowerInvariant())) {
            return
        }
        $rel = $_.FullName.Substring($baseLen)
        Sync-File $group $_.FullName (Join-Path $toDir $rel)
    }
}

# 1. catalog: 星表 / M45 星云光强场 / 行星降临曲线
Sync-File "catalog" (Join-Path $src "assets\starry_sky_catalog.bin") (Join-Path $dst "catalog\starry_sky_catalog.bin")
Sync-File "catalog" (Join-Path $src "assets\M45Reflection.dat") (Join-Path $dst "catalog\M45Reflection.dat")
Sync-File "catalog" (Join-Path $src "starry\planet_arrival_curves.bin") (Join-Path $dst "catalog\planet_arrival_curves.bin")

# 2. starry: res/raw 下星图配置 JSON
Sync-Dir "starry" (Join-Path $src "res\raw") (Join-Path $dst "starry") @(".json")

# 3. planets: 行星纹理、档案图片与多语言/图解 JSON
Sync-Dir "planets" (Join-Path $src "assets\starry\planets") (Join-Path $dst "planets\planets")
Sync-Dir "planets" (Join-Path $src "assets\starry\planet_archive") (Join-Path $dst "planets\planet_archive")
Get-ChildItem -LiteralPath (Join-Path $src "assets\starry") -Filter "planet-archive*.json" -File | ForEach-Object {
    Sync-File "planets" $_.FullName (Join-Path $dst ("planets\" + $_.Name))
}

# 4. legends: 88 星座神话传说插画
Sync-Dir "legends" (Join-Path $src "assets\starry\legends") (Join-Path $dst "legends")

# 5. crystal: BVH 水晶/钻石网格与 HDR 环境贴图
Sync-Dir "crystal" (Join-Path $src "assets\starry\crystal") (Join-Path $dst "crystal")

# 6. badges: 7 枚 3D 徽章网格、贴图、材质与静态 HDR 缩略图
Sync-Dir "badges" (Join-Path $src "assets\badges") (Join-Path $dst "badges")

# 7. companions: 5 只星灵动作视频与拎起静态图
Sync-Dir "companions" (Join-Path $src "assets\starry\companions") (Join-Path $dst "companions")

# 8. focus_audio: 16 首专注音乐/白噪音与星空环境底噪
Sync-Dir "focus_audio" (Join-Path $src "assets\focus_audio") (Join-Path $dst "focus_audio")

# 9. focus_spectra: 预计算 30fps x 6 频段频谱 .u8 与 manifest.json
Sync-Dir "focus_spectra" (Join-Path $src "assets\focus_spectra") (Join-Path $dst "focus_spectra")

# 10. sounds: res/raw 下 88 星座 / 8 行星 / 宝石完成音效
Sync-Dir "sounds" (Join-Path $src "res\raw") (Join-Path $dst "sounds") @(".m4a", ".ogg")

Write-Host "`n=== 资产同步统计 ==="
$totalFiles = 0
[int64]$totalBytes = 0
foreach ($k in $groupStats.Keys) {
    $st = $groupStats[$k]
    $mb = [Math]::Round($st.bytes / 1MB, 2)
    Write-Host ("  {0,-15} {1,4} files  {2,7:N2} MB" -f $k, $st.files, $mb)
    $totalFiles += $st.files
    $totalBytes += $st.bytes
}
$totalMb = [Math]::Round($totalBytes / 1MB, 2)
Write-Host ("  {0,-15} {1,4} files  {2,7:N2} MB" -f "TOTAL", $totalFiles, $totalMb)
Write-Host "新增/更新：$($script:copiedCount)  跳过(已同步)：$($script:skippedCount)  缺失/不一致：$($script:missingCount)"

if ($VerifyOnly -and $script:missingCount -gt 0) {
    exit 1
}
