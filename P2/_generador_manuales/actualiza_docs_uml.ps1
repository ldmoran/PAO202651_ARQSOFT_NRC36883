# Actualiza indices/campos de ERS, ECUD y Diccionario de los 4 proyectos y deja un PDF de cada uno en la carpeta de revision.
param([string]$Salida)
$P2 = Split-Path $PSScriptRoot -Parent
New-Item -ItemType Directory -Force $Salida | Out-Null
$w = New-Object -ComObject Word.Application
$w.Visible = $false; $w.DisplayAlerts = 0
try {
    foreach ($tg in "TG1.1", "TG1.2", "TG1.3", "TG1.4") {
        $r = (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$tg.*" }).FullName
        $docs = @()
        $docs += Get-ChildItem (Join-Path $r "01. UML\01. ERS") -Filter *.docx
        $docs += Get-ChildItem (Join-Path $r "01. UML\02. ECUD") -Filter *.docx
        $docs += Get-ChildItem (Join-Path $r "05. DOCUMENTACION\01. DICCIONARIO DE DATOS") -Filter *.docx
        foreach ($f in $docs) {
            $d = $w.Documents.Open($f.FullName)
            $d.Repaginate()
            foreach ($t in $d.TablesOfContents) { $t.Update() }
            foreach ($t in $d.TablesOfFigures) { $t.Update() }
            $d.Fields.Update() | Out-Null
            foreach ($t in $d.TablesOfContents) { $t.Update() }
            foreach ($t in $d.TablesOfFigures) { $t.Update() }
            $d.Save()
            $pdf = Join-Path $Salida ($tg + "_" + [IO.Path]::GetFileNameWithoutExtension($f.Name) + ".pdf")
            $d.ExportAsFixedFormat($pdf, 17)
            Write-Host ("{0} {1} paginas={2}" -f $tg, $f.Name, $d.ComputeStatistics(2))
            $d.Close($false)
        }
    }
}
finally { $w.Quit() }
