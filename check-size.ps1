Get-ChildItem -Force | ForEach-Object {
    $s = (Get-ChildItem -Recurse -Force $_ -ErrorAction SilentlyContinue | Measure-Object -Property Length -Sum).Sum
    [PSCustomObject]@{Name=$_.Name; SizeMB=[math]::Round($s/1MB,2)}
} | Sort-Object SizeMB -Descending | Select-Object -First 30