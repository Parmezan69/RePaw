param([Parameter(Mandatory=$true)][string]$Source, [string]$Output = 'gallery.jpg')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$shots = @(Get-ChildItem -LiteralPath $Source -Filter '*.png' | Sort-Object Name)
if ($shots.Count -eq 0) { throw 'No screenshots found' }
$sheet = New-Object System.Drawing.Bitmap(1280, ([int][Math]::Ceiling($shots.Count / 5.0) * 600))
$gfx = [System.Drawing.Graphics]::FromImage($sheet)
$font = New-Object System.Drawing.Font('Arial', 10)
try {
    $gfx.Clear([System.Drawing.Color]::FromArgb(48,48,48))
    for ($i=0; $i -lt $shots.Count; $i++) {
        $shot = [System.Drawing.Image]::FromFile($shots[$i].FullName)
        try {
            $x = ($i % 5) * 256
            $y = [int][Math]::Floor($i / 5) * 600
            $gfx.DrawString($shots[$i].BaseName, $font, [System.Drawing.Brushes]::White, $x, $y)
            $ratio = [Math]::Min(250.0 / $shot.Width, 565.0 / $shot.Height)
            $gfx.DrawImage($shot, $x, ($y+25), [int]($shot.Width*$ratio), [int]($shot.Height*$ratio))
        } finally { $shot.Dispose() }
    }
    $sheet.Save([System.IO.Path]::GetFullPath($Output))
} finally { $gfx.Dispose(); $font.Dispose(); $sheet.Dispose() }
