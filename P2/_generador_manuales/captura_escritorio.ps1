param([string]$Tg, [string]$Url)
# Abre el cliente de escritorio WPF (BlazorWebView), inicia sesion con el usuario de demostracion y guarda 2 capturas de la ventana.
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @"
using System; using System.Runtime.InteropServices;
public class W { [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
 [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
 [DllImport("user32.dll")] public static extern bool MoveWindow(IntPtr h, int x, int y, int w, int hh, bool r);
 [StructLayout(LayoutKind.Sequential)] public struct RECT { public int L, T, R, B; } }
"@
$P2 = Split-Path $PSScriptRoot -Parent
$dir = (Get-ChildItem $P2 -Directory | Where-Object { $_.Name -like "$Tg*" }).FullName
$exe = Get-ChildItem (Join-Path $dir "04. CLIESC\ClienteEscritorio\bin") -Recurse -Filter ClienteEscritorio.exe | Sort-Object LastWriteTime -Descending | Select-Object -First 1
$env:EUREKA_URL = $Url
$proc = Start-Process $exe.FullName -PassThru -WorkingDirectory $exe.DirectoryName
Start-Sleep 12
$proc.Refresh()
$h = $proc.MainWindowHandle
[W]::MoveWindow($h, 80, 40, 1200, 800, $true) | Out-Null
[W]::SetForegroundWindow($h) | Out-Null
Start-Sleep 2
function Shot($nombre) {
    $r = New-Object W+RECT; [W]::GetWindowRect($h, [ref]$r) | Out-Null
    $bmp = New-Object System.Drawing.Bitmap ($r.R - $r.L), ($r.B - $r.T)
    $g = [System.Drawing.Graphics]::FromImage($bmp); $g.CopyFromScreen($r.L, $r.T, 0, 0, $bmp.Size)
    $bmp.Save((Join-Path $PSScriptRoot "capturas\$Tg\$nombre.png"), [System.Drawing.Imaging.ImageFormat]::Png)
}
Shot "11_escritorio_login"
$clave = if ($env:EUREKA_DEMO_CLAVE) { $env:EUREKA_DEMO_CLAVE } else { "Eureka2026!" }
[System.Windows.Forms.SendKeys]::SendWait("{TAB}")
Start-Sleep -Milliseconds 400
[System.Windows.Forms.SendKeys]::SendWait("lmoran{TAB}")
Start-Sleep -Milliseconds 400
[System.Windows.Forms.SendKeys]::SendWait(($clave -replace '([+^%~(){}\[\]])', '{$1}') + "{ENTER}")
Start-Sleep 16
Shot "12_escritorio_cuentas"
Stop-Process -Id $proc.Id -Force
Write-Host "listo $Tg"

