param(
    [Parameter(Mandatory = $true)][string]$Source,
    [Parameter(Mandatory = $true)][string]$Destination
)

# Mechanical nearest-neighbour export of a generated icon; original art remains untouched.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$sourcePath = (Resolve-Path -LiteralPath $Source).Path
$destinationPath = [System.IO.Path]::GetFullPath($Destination)
if (Test-Path -LiteralPath $destinationPath) { throw "Refusing to overwrite $destinationPath" }
[System.IO.Directory]::CreateDirectory([System.IO.Path]::GetDirectoryName($destinationPath)) | Out-Null
$sourceImage = [System.Drawing.Image]::FromFile($sourcePath)
$resultImage = [System.Drawing.Bitmap]::new(32, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$canvas = [System.Drawing.Graphics]::FromImage($resultImage)
try {
    $canvas.Clear([System.Drawing.Color]::Transparent)
    $canvas.CompositingMode = [System.Drawing.Drawing2D.CompositingMode]::SourceCopy
    $canvas.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $canvas.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
    $scale = [Math]::Min(32.0 / $sourceImage.Width, 32.0 / $sourceImage.Height)
    $width = [Math]::Max(1, [int][Math]::Round($sourceImage.Width * $scale))
    $height = [Math]::Max(1, [int][Math]::Round($sourceImage.Height * $scale))
    $rectangle = [System.Drawing.Rectangle]::new([int]((32 - $width) / 2), [int]((32 - $height) / 2), $width, $height)
    $canvas.DrawImage($sourceImage, $rectangle, 0, 0, $sourceImage.Width, $sourceImage.Height, [System.Drawing.GraphicsUnit]::Pixel)
    $resultImage.Save($destinationPath, [System.Drawing.Imaging.ImageFormat]::Png)
    Write-Output "Exported 32x32 RGBA icon: $destinationPath"
} finally {
    $canvas.Dispose()
    $resultImage.Dispose()
    $sourceImage.Dispose()
}
