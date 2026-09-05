# ============================================================
# Script: Backdate commits across Jul-Aug 2026
# Muc dich: Chia cac file thay doi thanh tung commit nho,
#            moi ngay 2 commit, trai deu qua Jul-Aug 2026
# ============================================================

Set-Location "d:\RestfulAPI\hoidanit-spring-rest-final"

# ---- BUOC 1: Lay danh sach tat ca file thay doi ----
Write-Host "`n[1/4] Dang lay danh sach file..." -ForegroundColor Cyan

# Stage tat ca de lay danh sach file cu the (expand thu muc)
git add .
$allFiles = git diff --cached --name-only
$totalFiles = $allFiles.Count
Write-Host "    Tong so file: $totalFiles" -ForegroundColor Yellow

# Unstage tat ca (giu nguyen working tree)
git restore --staged .
Write-Host "    Da unstage. San sang commit tung file." -ForegroundColor Green

# ---- BUOC 2: Tao danh sach ngay target ----
Write-Host "`n[2/4] Tao danh sach ngay target (Jul 1 - Aug 31, 2026)..." -ForegroundColor Cyan

$targetDates = @()

# Thang 7 (July): ngay 1-31
for ($d = 1; $d -le 31; $d++) {
    $dateStr = "2026-07-{0:D2}" -f $d
    $targetDates += $dateStr
    $targetDates += $dateStr  # 2 commits/ngay
}

# Thang 8 (August): ngay 1-19 va 21-31 (bo qua Aug 20 da co Initial commit)
for ($d = 1; $d -le 19; $d++) {
    $dateStr = "2026-08-{0:D2}" -f $d
    $targetDates += $dateStr
    $targetDates += $dateStr
}
for ($d = 21; $d -le 31; $d++) {
    $dateStr = "2026-08-{0:D2}" -f $d
    $targetDates += $dateStr
    $targetDates += $dateStr
}

Write-Host "    Tong slots ngay co san: $($targetDates.Count) (du cho $totalFiles files)" -ForegroundColor Yellow

# ---- BUOC 3: Commit tung file voi ngay backdated ----
Write-Host "`n[3/4] Bat dau commit tung file voi ngay backdated..." -ForegroundColor Cyan

$commitCount = 0
for ($i = 0; $i -lt $allFiles.Count; $i++) {
    $file = $allFiles[$i]
    $dateIdx = [Math]::Min($i, $targetDates.Count - 1)
    $date = $targetDates[$dateIdx]

    # Tao gio ngau nhien tu 9h sang den 7h toi
    $hour = Get-Random -Minimum 9 -Maximum 19
    $minute = Get-Random -Minimum 0 -Maximum 59
    $second = Get-Random -Minimum 0 -Maximum 59
    $dateTime = "$date {0:D2}:{1:D2}:{2:D2} +0700" -f $hour, $minute, $second

    # Stage file
    git add -- $file

    # Kiem tra co gi de commit khong
    $staged = git diff --cached --name-only
    if (-not $staged) {
        Write-Host "    [skip] $file (khong co thay doi)" -ForegroundColor DarkGray
        continue
    }

    # Tao commit message phu hop
    $fileName = Split-Path $file -Leaf
    $ext = [System.IO.Path]::GetExtension($fileName)
    $baseName = [System.IO.Path]::GetFileNameWithoutExtension($fileName)

    if ($file -like "*/test/*" -or $fileName -like "*Test*") {
        $msg = "test: add unit tests for $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/controller/*") {
        $msg = "feat: add REST controller $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/service/*") {
        $msg = "feat: implement service layer $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/repository/*") {
        $msg = "feat: add repository $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/config/*") {
        $msg = "config: configure $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/security/*") {
        $msg = "security: implement $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/exception/*") {
        $msg = "feat: add exception handling $baseName"
    } elseif ($ext -eq ".java" -and $file -like "*/dto/*") {
        $msg = "feat: add DTO $baseName"
    } elseif ($ext -eq ".java") {
        $msg = "feat: implement $baseName"
    } elseif ($ext -eq ".yml" -or $ext -eq ".yaml") {
        $msg = "config: update $fileName"
    } elseif ($ext -eq ".xml") {
        $msg = "build: update project dependencies"
    } elseif ($ext -eq ".md") {
        $msg = "docs: update $fileName"
    } else {
        $msg = "chore: update $fileName"
    }

    # Set ngay qua env variable
    $env:GIT_AUTHOR_DATE = $dateTime
    $env:GIT_COMMITTER_DATE = $dateTime

    # Thuc hien commit
    git commit -m $msg | Out-Null

    $commitCount++
    $percent = [int](($i + 1) / $allFiles.Count * 100)
    Write-Host "    [$percent%] Commit #$commitCount | $date | $fileName" -ForegroundColor Green
}

# Xoa env var
Remove-Item Env:GIT_AUTHOR_DATE -ErrorAction SilentlyContinue
Remove-Item Env:GIT_COMMITTER_DATE -ErrorAction SilentlyContinue

# ---- BUOC 4: Ket qua ----
Write-Host "`n[4/4] Hoan thanh!" -ForegroundColor Cyan
Write-Host "    Tong commit da tao: $commitCount" -ForegroundColor Yellow
Write-Host "    Trai deu tu: 2026-07-01 den 2026-08-31" -ForegroundColor Yellow

Write-Host "`n--- Kiem tra git log ---" -ForegroundColor Magenta
git log --format="%h %ad %s" --date=short -n 10

Write-Host "`nDe push len GitHub, chay lenh sau:" -ForegroundColor White
Write-Host "    git push -f origin main" -ForegroundColor Green
Write-Host ""
