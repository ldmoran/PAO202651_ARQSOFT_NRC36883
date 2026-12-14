# Version ligera: actualiza solo indices (sin recalcular todos los campos), guarda y exporta a PDF.
param([Parameter(Mandatory = $true)][string]$Docx, [string]$Pdf = "")
$Docx = (Resolve-Path $Docx).Path
if (-not $Pdf) { $Pdf = [System.IO.Path]::ChangeExtension($Docx, ".pdf") }
$w = New-Object -ComObject Word.Application
$w.Visible = $false; $w.DisplayAlerts = 0
try {
    $d = $w.Documents.Open($Docx)
    foreach ($t in $d.TablesOfContents) { $t.Update() }
    foreach ($t in $d.TablesOfFigures) { $t.Update() }
    $d.Save()
    $d.ExportAsFixedFormat($Pdf, 17)
    "paginas: " + $d.ComputeStatistics(2)
    $d.Close($false)
}
finally { $w.Quit() }
