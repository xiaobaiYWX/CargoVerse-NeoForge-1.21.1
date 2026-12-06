param([Parameter(Mandatory=$true)][string]$InputJson,[Parameter(Mandatory=$true)][string]$OutputDirectory,[switch]$IncludeCutaway)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$models=Get-Content -LiteralPath $InputJson -Raw -Encoding UTF8 | ConvertFrom-Json
[System.IO.Directory]::CreateDirectory($OutputDirectory) | Out-Null
$font=[System.Drawing.Font]::new('Microsoft YaHei',16)
$smallFont=[System.Drawing.Font]::new('Microsoft YaHei',10)
$textBrush=[System.Drawing.SolidBrush]::new([System.Drawing.Color]::FromArgb(38,56,47))
function Get-BlockColor([string]$Block) {
    switch -Regex ($Block) {
        'black_concrete|blackstone' { return @(38,40,44,255) }
        'crying_obsidian|amethyst|purple_terracotta' { return @(117,78,150,255) }
        'cyan_terracotta' { return @(76,106,113,255) }
        '^blue_concrete' { return @(48,68,145,255) }
        'light_gray_concrete' { return @(179,179,169,255) }
        'weathered_cut_copper' { return @(81,144,121,255) }
        'exposed_cut_copper' { return @(163,118,91,255) }
        'purple_stained_glass' { return @(151,94,187,80) }
        'cyan_stained_glass' { return @(80,155,169,65) }
        'lime_stained_glass' { return @(119,184,81,65) }
        'orange_wool|orange_stained_glass' { return @(199,112,47,230) }
        'brown_wool' { return @(107,73,46,255) }
        'iron_block|iron_bars' { return @(191,202,208,255) }
        'yellow' { return @(220,174,46,255) }
        'deepslate|basalt' { return @(65,70,73,255) }
        'gray_concrete' { return @(108,115,119,255) }
        'iron_ore' { return @(158,140,119,255) }
        'copper_ore' { return @(136,153,132,255) }
        '^tuff' { return @(128,131,117,255) }
        '^sand' { return @(219,207,154,255) }
        'glass' { return @(140,192,200,55) }
        '^water' { return @(61,143,186,130) }
        'dark_prismarine' { return @(58,108,102,255) }
        'green|lime' { return @(95,128,67,255) }
        'quartz|calcite|white_wool|white_concrete' { return @(230,233,214,255) }
        'wheat|hay_block' { return @(194,168,70,255) }
        'farmland|dirt' { return @(106,80,57,255) }
        'carrots|potatoes|azalea|moss|fern|leaves' { return @(105,152,62,255) }
        'beetroots' { return @(120,119,55,255) }
        'lantern' { return @(244,192,76,255) }
        'chain' { return @(70,77,80,255) }
        'stone|andesite' { return @(157,164,155,255) }
        'birch' { return @(215,197,143,255) }
        'spruce|barrel' { return @(131,98,61,255) }
        'oak|bookshelf|crafting' { return @(174,141,91,255) }
        default { return @(187,173,140,255) }
    }
}
function Draw-Model($Model,[string]$Mode) {
    $bitmap=[System.Drawing.Bitmap]::new(800,620)
    $graphics=[System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode=[System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.Clear([System.Drawing.Color]::FromArgb(242,244,235))
    $cut=if($Mode -eq 'cutaway'){4}else{100}
    $voxels=@($Model.blocks | Where-Object { [int]$_[1] -le $cut })
    $lookup=@{}; foreach($v in $voxels){$lookup["$($v[0]),$($v[1]),$($v[2])"]=[string]$v[3]}
    $rawMin=[double]::PositiveInfinity;$rawMax=[double]::NegativeInfinity
    foreach($v in $voxels){
        $raw=([double]$v[0]+[double]$Model.d-[double]$v[2])*.5-[double]$v[1]
        $rawMin=[Math]::Min($rawMin,$raw-1.5);$rawMax=[Math]::Max($rawMax,$raw+.5)
    }
    $scale=[Math]::Min([Math]::Min(12.1,650.0/([int]$Model.w+[int]$Model.d)),475.0/($rawMax-$rawMin))
    $sx=400+([int]$Model.d-[int]$Model.w)*$scale/2
    $sy=95-$rawMin*$scale+(475-($rawMax-$rawMin)*$scale)/2
    function Project([double]$X,[double]$Y,[double]$Z) {
        $q=[double]$Model.d-$Z
        [System.Drawing.PointF]::new([single]($sx+($X-$q)*$scale),[single]($sy+($X+$q)*$scale*.5-$Y*$scale))
    }
    $sorted=$voxels | Sort-Object { [double]$_[0]-[double]$_[2]+[double]$_[1] }
    foreach($v in $sorted){
        $x=[double]$v[0];$y=[double]$v[1];$z=[double]$v[2];$block=[string]$v[3]
        $color=Get-BlockColor $block
        $low=$y;$high=$y+1;$inset=0.0
        if($block -match '_slab\[type=bottom'){$high=$y+.5}
        if($block -match '_slab\[type=top'){$low=$y+.5}
        if($block -match 'carpet'){$high=$y+.08}
        if($block -match '^chain'){$inset=.43}
        if($block -match '^lantern'){$inset=.23;$high=$y+.65}
        if($block -match 'potted_|_bush|azalea$'){$inset=.18;$high=$y+.7}
        if($block -match 'wheat|carrots|beetroots|potatoes'){$inset=.07;$high=$y+.65}
        $faces=@(
            @{neighbor="$([int]$x+1),$([int]$y),$([int]$z)";shade=.72;points=@((Project ($x+1-$inset) $low ($z+$inset)),(Project ($x+1-$inset) $low ($z+1-$inset)),(Project ($x+1-$inset) $high ($z+1-$inset)),(Project ($x+1-$inset) $high ($z+$inset)))},
            @{neighbor="$([int]$x),$([int]$y),$([int]$z-1)";shade=.85;points=@((Project ($x+$inset) $low ($z+$inset)),(Project ($x+1-$inset) $low ($z+$inset)),(Project ($x+1-$inset) $high ($z+$inset)),(Project ($x+$inset) $high ($z+$inset)))},
            @{neighbor="$([int]$x),$([int]$y+1),$([int]$z)";shade=1.0;points=@((Project ($x+$inset) $high ($z+$inset)),(Project ($x+1-$inset) $high ($z+$inset)),(Project ($x+1-$inset) $high ($z+1-$inset)),(Project ($x+$inset) $high ($z+1-$inset)))}
        )
        foreach($face in $faces){
            $neighbor=$lookup[$face.neighbor]
            if($neighbor -and $neighbor -notmatch 'glass|chain|lantern|carpet|slab|fence|stairs|wheat|carrots|potatoes|beetroots|potted_|azalea') {continue}
            if($block -match 'glass' -and $neighbor -match 'glass'){continue}
            $rgb=[System.Drawing.Color]::FromArgb($color[3],[int]($color[0]*$face.shade),[int]($color[1]*$face.shade),[int]($color[2]*$face.shade))
            $brush=[System.Drawing.SolidBrush]::new($rgb)
            $graphics.FillPolygon($brush,[System.Drawing.PointF[]]$face.points);$brush.Dispose()
            if($block -match 'glass'){
                $pen=[System.Drawing.Pen]::new([System.Drawing.Color]::FromArgb(130,135,180,180),.45)
                $graphics.DrawPolygon($pen,[System.Drawing.PointF[]]$face.points);$pen.Dispose()
            }
        }
    }
    $graphics.DrawString([string]$Model.title,$font,$textBrush,24,22)
    $subtitle=if($Mode -eq 'cutaway'){'离线剖视示意 · 隐去 Y > 4 的方块'}else{'离线体块示意 · 非游戏截图，材质与楼梯形状有简化'}
    $graphics.DrawString($subtitle,$smallFont,$textBrush,24,55)
    $graphics.DrawString([string]$Model.id,$smallFont,$textBrush,24,586)
    $file=Join-Path $OutputDirectory "$($Model.id)_$Mode.png"
    $bitmap.Save($file,[System.Drawing.Imaging.ImageFormat]::Png)
    $graphics.Dispose();$bitmap.Dispose()
    return $file
}
$files=@();foreach($m in $models){$files+=Draw-Model $m 'exterior';if($IncludeCutaway){Draw-Model $m 'cutaway' | Out-Null}}
$sheet=[System.Drawing.Bitmap]::new(1600,[int]([Math]::Ceiling($models.Count/2.0)*620));$sg=[System.Drawing.Graphics]::FromImage($sheet)
$sg.Clear([System.Drawing.Color]::FromArgb(242,244,235))
for($i=0;$i -lt $models.Count;$i++){
    $image=[System.Drawing.Image]::FromFile($files[$i]);$col=$i%2;$row=[Math]::Floor($i/2)
    $sg.DrawImage($image,($col*800),($row*620),800,620);$image.Dispose()
}
$sheet.Save((Join-Path $OutputDirectory 'overview.png'),[System.Drawing.Imaging.ImageFormat]::Png)
$sg.Dispose();$sheet.Dispose();$font.Dispose();$smallFont.Dispose();$textBrush.Dispose()
Write-Output "Rendered $($files.Count) geometry previews and overview.png"
