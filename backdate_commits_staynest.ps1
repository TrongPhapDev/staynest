# ============================================================
# Script: backdate_commits_staynest.ps1
# Mục đích: Chia 53 file chưa commit thành các batch ngẫu nhiên
#           1-3 file/commit, push vào các ngày trống trên git
# ============================================================

Set-Location "d:\fullstack\Project\staynest"

# ---- 1. Lấy danh sách các ngày ĐÃ có commit ----
Write-Host "==> Lấy danh sách ngày đã có commit..." -ForegroundColor Cyan
$existingDates = git log --format="%ad" --date=short | Sort-Object -Unique
Write-Host "Ngày đã có commit:" -ForegroundColor Yellow
$existingDates | ForEach-Object { Write-Host "  $_" }

# ---- 2. Xác định khoảng ngày (từ commit đầu tiên đến hôm nay - 1 ngày) ----
$firstDate = [datetime]"2026-07-01"   # Ngày commit đầu tiên
$lastDate  = (Get-Date).AddDays(-1)   # Không commit vào hôm nay

# ---- 3. Tìm các ngày TRỐNG (chưa có commit) ----
$emptyDates = @()
$d = $firstDate
while ($d -le $lastDate) {
    $ds = $d.ToString("yyyy-MM-dd")
    if ($existingDates -notcontains $ds) {
        $emptyDates += $ds
    }
    $d = $d.AddDays(1)
}

Write-Host "`n==> Tìm được $($emptyDates.Count) ngày trống." -ForegroundColor Cyan

# ---- 4. Lấy danh sách tất cả files cần commit ----
Write-Host "`n==> Lấy danh sách files cần commit..." -ForegroundColor Cyan

# Lấy files đã modified/deleted (tracked)
$trackedChanges = git diff --name-only HEAD 2>$null
# Lấy files untracked mới
$untrackedFiles = git ls-files --others --exclude-standard 2>$null
# Lấy deleted files
$deletedFiles = @(git ls-files --deleted 2>$null)

# Gộp tất cả
$allFiles = @()
if ($trackedChanges) { $allFiles += $trackedChanges }
if ($untrackedFiles) { $allFiles += $untrackedFiles }

# Loại bỏ trùng lặp
$allFiles = $allFiles | Sort-Object -Unique

Write-Host "Tổng số items cần commit: $($allFiles.Count)" -ForegroundColor Yellow
$allFiles | ForEach-Object { Write-Host "  $_" -ForegroundColor Gray }

# ---- 5. Chia files thành batches ngẫu nhiên 1-3 ----
# Đảm bảo số batch <= số ngày trống
Write-Host "`n==> Chia files thành batches ngẫu nhiên (1-3 file/batch)..." -ForegroundColor Cyan
Write-Host "    (Đảm bảo số batch <= $($emptyDates.Count) ngày trống)" -ForegroundColor Gray

$maxAttempts = 100
$attempt = 0
$batches = @()

do {
    $attempt++
    # Xáo trộn danh sách files ngẫu nhiên
    $shuffledFiles = $allFiles | Get-Random -Count $allFiles.Count

    $batches = @()
    $i = 0
    while ($i -lt $shuffledFiles.Count) {
        $batchSize = Get-Random -Minimum 1 -Maximum 4  # 1, 2, hoặc 3
        $remaining = $shuffledFiles.Count - $i
        if ($batchSize -gt $remaining) { $batchSize = $remaining }
        
        $batch = @($shuffledFiles[$i..($i + $batchSize - 1)])
        $batches += ,@($batch)
        $i += $batchSize
    }
    
    if ($attempt % 10 -eq 0) {
        Write-Host "    Thử lần $attempt... (batch hiện tại: $($batches.Count))" -ForegroundColor Gray
    }
} while ($batches.Count -gt $emptyDates.Count -and $attempt -lt $maxAttempts)

if ($batches.Count -gt $emptyDates.Count) {
    Write-Host "[ERROR] Không thể chia đủ batch sau $maxAttempts lần thử. Tăng batch size tối thiểu lên 2." -ForegroundColor Red
    # Fallback: chia với batch size tối thiểu 2
    $batches = @()
    $i = 0
    while ($i -lt $shuffledFiles.Count) {
        $batchSize = Get-Random -Minimum 2 -Maximum 4  # 2 hoặc 3
        $remaining = $shuffledFiles.Count - $i
        if ($batchSize -gt $remaining) { $batchSize = $remaining }
        $batch = @($shuffledFiles[$i..($i + $batchSize - 1)])
        $batches += ,@($batch)
        $i += $batchSize
    }
    Write-Host "  Fallback: Tạo được $($batches.Count) batch (batch size 2-3)." -ForegroundColor Yellow
}

Write-Host "Tạo được $($batches.Count) batch:" -ForegroundColor Yellow
for ($b = 0; $b -lt $batches.Count; $b++) {
    Write-Host "  Batch $($b+1): $($batches[$b] -join ', ')" -ForegroundColor Gray
}

# ---- 6. Kiểm tra đủ ngày trống không ----
if ($emptyDates.Count -lt $batches.Count) {
    Write-Host "`n[ERROR] Không đủ ngày trống! Cần $($batches.Count) ngày nhưng chỉ có $($emptyDates.Count) ngày trống." -ForegroundColor Red
    exit 1
}

# ---- 7. Chọn ngày ngẫu nhiên từ danh sách ngày trống (đảm bảo thứ tự tăng dần) ----
Write-Host "`n==> Chọn ngày cho từng batch..." -ForegroundColor Cyan
$selectedDates = $emptyDates | Get-Random -Count $batches.Count | Sort-Object
Write-Host "Ngày được chọn:" -ForegroundColor Yellow
$selectedDates | ForEach-Object { Write-Host "  $_" -ForegroundColor Gray }

# ---- 8. Thực hiện commit từng batch ----
Write-Host "`n==> Bắt đầu commit từng batch..." -ForegroundColor Cyan

for ($b = 0; $b -lt $batches.Count; $b++) {
    $batch = @($batches[$b])
    $commitDate = $selectedDates[$b]
    
    Write-Host "`n--- Batch $($b+1)/$($batches.Count) | Ngày: $commitDate ---" -ForegroundColor Magenta
    
    # Stage các files trong batch
    foreach ($file in $batch) {
        if ($deletedFiles -contains $file) {
            Write-Host "  [DELETE] git rm: $file" -ForegroundColor Red
            git rm --cached "$file" 2>$null
        } else {
            Write-Host "  [ADD]    git add: $file" -ForegroundColor Green
            git add "$file"
        }
    }
    
    # Tạo commit message dựa trên tên file đầu tiên
    $firstFile = $batch[0]
    $fileName = [System.IO.Path]::GetFileNameWithoutExtension($firstFile)
    
    # Xác định prefix dựa trên tên file/đường dẫn
    $prefix = "chore"
    if ($firstFile -match "Test|IntegrationTest") { $prefix = "test" }
    elseif ($firstFile -match "security|Security") { $prefix = "security" }
    elseif ($firstFile -match "config|Config|application") { $prefix = "config" }
    elseif ($firstFile -match "Exception|exception") { $prefix = "fix" }
    elseif ($firstFile -match "dto|DTO|Request|Response") { $prefix = "feat" }
    elseif ($firstFile -match "\.java$") { $prefix = "feat" }
    elseif ($firstFile -match "\.yml$|\.yaml$|\.properties$") { $prefix = "config" }
    elseif ($firstFile -match "\.md$|\.docx$") { $prefix = "docs" }
    elseif ($firstFile -match "\.cmd$|\.ps1$|\.sh$") { $prefix = "chore" }
    
    # Tạo feature name từ tên file (camelCase -> words)
    $featureName = $fileName -creplace "([A-Z])", " $1" -replace "^\s+", "" -replace "  +", " "
    $featureName = $featureName.Trim().ToLower()
    if ($featureName -eq "") { $featureName = $fileName.ToLower() }
    
    $commitMsg = "${prefix}: add ${featureName}"
    
    # Random thời gian trong giờ làm việc
    $hour   = Get-Random -Minimum 9 -Maximum 18
    $minute = Get-Random -Minimum 0 -Maximum 59
    $second = Get-Random -Minimum 0 -Maximum 59
    $dateStr = "${commitDate}T$($hour.ToString('00')):$($minute.ToString('00')):$($second.ToString('00'))+07:00"
    
    Write-Host "  Commit: $commitMsg" -ForegroundColor White
    Write-Host "  Date:   $dateStr" -ForegroundColor White
    
    $env:GIT_AUTHOR_DATE    = $dateStr
    $env:GIT_COMMITTER_DATE = $dateStr
    
    git commit -m "$commitMsg"
    
    if ($LASTEXITCODE -ne 0) {
        Write-Host "  [ERROR] Commit thất bại! Dừng lại." -ForegroundColor Red
        $env:GIT_AUTHOR_DATE    = $null
        $env:GIT_COMMITTER_DATE = $null
        exit 1
    }
    
    Write-Host "  [OK] Commit thành công!" -ForegroundColor Green
}

# Reset env variables
$env:GIT_AUTHOR_DATE    = $null
$env:GIT_COMMITTER_DATE = $null

# ---- 9. Push lên git ----
Write-Host "`n==> Push lên remote git..." -ForegroundColor Cyan
git push

if ($LASTEXITCODE -eq 0) {
    Write-Host "`n[SUCCESS] Đã push $($batches.Count) commits thành công!" -ForegroundColor Green
    Write-Host "Tổng số file đã commit: $($allFiles.Count)" -ForegroundColor Green
} else {
    Write-Host "`n[ERROR] Push thất bại! Kiểm tra kết nối hoặc quyền truy cập." -ForegroundColor Red
    exit 1
}

Write-Host "`n==> Hoàn thành!" -ForegroundColor Cyan
