# Abre el Word generado en Microsoft Word, actualiza indices y campos, lo guarda y lo exporta a PDF (para revisar el aspecto final).
param([Parameter(Mandatory = $true)][string]$Docx, [string]$Pdf = "")
$ErrorActionPreference = "Stop"
$Docx = (Resolve-Path $Docx).Path
if (-not $Pdf) { $Pdf = [System.IO.Path]::ChangeExtension($Docx, ".pdf") }
$w = New-Object -ComObject Word.Application
$w.Visible = $false
$w.DisplayAlerts = 0
try {
    $d = $w.Documents.Open($Docx)
    $d.Repaginate()
    foreach ($t in $d.TablesOfContents) { $t.Update() }
    foreach ($t in $d.TablesOfFigures) { $t.Update() }
    $d.Fields.Update() | Out-Null
    foreach ($t in $d.TablesOfContents) { $t.Update() }
    foreach ($t in $d.TablesOfFigures) { $t.Update() }
    $d.Save()
    $d.ExportAsFixedFormat($Pdf, 17)
    "paginas: " + $d.ComputeStatistics(2)
    $d.Close($false)
}
finally {
    $w.Quit()
}
