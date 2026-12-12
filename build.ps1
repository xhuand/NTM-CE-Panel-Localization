<#
  构建 NTM 控制面板汉化附属包（coremod）

  用法：
    .\build.ps1
    .\build.ps1 -McDir "D:\PCL2\.minecraft" -Output "build"

  依赖：JDK 8+（javac / jar 在 PATH 里，或用 -Jdk 指定目录）
#>
param(
    [string]$McDir   = "D:\PCL2\.minecraft",
    [string]$Jdk     = "D:\Program Files\Java\jdk-21",
    [string]$Output  = "build"
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot

$javac = Join-Path $Jdk "bin\javac.exe"
$jar   = Join-Path $Jdk "bin\jar.exe"
if (-not (Test-Path $javac)) { throw "找不到 javac：$javac（用 -Jdk 指定 JDK 目录）" }

$lw    = Join-Path $McDir "libraries\net\minecraft\launchwrapper\1.12\launchwrapper-1.12.jar"
$forge = Join-Path $McDir "libraries\net\minecraftforge\forge\1.12.2-14.23.5.2859\forge-1.12.2-14.23.5.2859.jar"
$asm   = Join-Path $McDir "libraries\org\ow2\asm\asm-debug-all\5.2\asm-debug-all-5.2.jar"
foreach ($p in @($lw, $forge, $asm)) {
    if (-not (Test-Path $p)) { throw "缺少依赖 jar：$p" }
}
$cp = "$lw;$forge;$asm"

$classes = Join-Path $root "$Output\classes"
$dist    = Join-Path $root "$Output"
Remove-Item $classes -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes | Out-Null

Write-Host "编译源码 ..."
$sources = Get-ChildItem (Join-Path $root "src\main\java\dsh") -Filter *.java | ForEach-Object { $_.FullName }
& $javac --release 8 -encoding UTF-8 -nowarn -cp $cp -d $classes $sources
if ($LASTEXITCODE -ne 0) { throw "编译失败" }

$manifest = Join-Path $root "src\main\resources\META-INF\MANIFEST.MF"
$outJar   = Join-Path $dist "NTM面板汉化_附属包.jar"
Remove-Item $outJar -Force -ErrorAction SilentlyContinue
& $jar cfm $outJar $manifest -C $classes .
if ($LASTEXITCODE -ne 0) { throw "打包失败" }

$size = (Get-Item $outJar).Length
$hash = (Get-FileHash $outJar -Algorithm SHA256).Hash
Write-Host ""
Write-Host "完成：$outJar"
Write-Host ("大小：{0} 字节" -f $size)
Write-Host "SHA256：$hash"
