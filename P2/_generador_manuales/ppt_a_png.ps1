param([string]$Archivo, [string]$Salida, [int[]]$Diapositivas)
# Exporta algunas diapositivas de una presentacion a PNG para revisarlas (PowerPoint COM).
New-Item -ItemType Directory -Force $Salida | Out-Null
$app = New-Object -ComObject PowerPoint.Application
$p = $app.Presentations.Open($Archivo, $true, $false, $false)
$n = $p.Slides.Count
foreach ($i in $Diapositivas) { if ($i -le $n) { $p.Slides.Item($i).Export((Join-Path $Salida "s$i.png"), "PNG", 960, 540) } }
$p.Close(); $app.Quit()
Write-Host "diapositivas: $n"
