param([string]$Classpath=$env:IF_CLASSPATH)
$ErrorActionPreference="Stop"
Set-Location $PSScriptRoot
if(!$Classpath){throw "Pass -Classpath as described in README.md"}
$jdk=Join-Path $env:JAVA_HOME bin
$dir="build/classes-"+[guid]::NewGuid().ToString("N")
New-Item -ItemType Directory $dir -Force|Out-Null
$src=Get-ChildItem src/main/java -Recurse -Filter *.java|ForEach-Object FullName
& "$jdk/javac.exe" -encoding UTF-8 -proc:none -cp $Classpath -d $dir $src
if($LASTEXITCODE){throw "Compilation failed"}
& "$jdk/jar.exe" cf build/InterfaceFlow-Fabric-1.2.0-rc.4.33.jar -C $dir . -C src/main/resources .
if($LASTEXITCODE){throw "Packaging failed"}
