$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$dist = Join-Path $root 'dist'
$classes = Join-Path $root 'build\classes'
$package = Join-Path $root 'build\package'
$appImage = Join-Path $dist 'Folder Archiver'
$jdkBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' } else { $null }
$javac = if ($jdkBin) { Join-Path $jdkBin 'javac.exe' } else { 'javac' }
$jpackage = if ($jdkBin) { Join-Path $jdkBin 'jpackage.exe' } else { 'jpackage' }

if (-not (Get-Command $javac -ErrorAction SilentlyContinue) -and -not (Test-Path $javac)) {
    throw 'JDK 17 or newer is required. Set JAVA_HOME to your JDK folder.'
}
if (-not (Get-Command $jpackage -ErrorAction SilentlyContinue) -and -not (Test-Path $jpackage)) {
    throw 'jpackage was not found. Install JDK 17 or newer and set JAVA_HOME.'
}

Remove-Item -LiteralPath $dist -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item -LiteralPath (Join-Path $root 'build') -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes | Out-Null
New-Item -ItemType Directory -Force -Path $package | Out-Null
New-Item -ItemType Directory -Force -Path $dist | Out-Null

& $javac --release 17 -encoding UTF-8 -d $classes (Join-Path $root 'src\Main.java')
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }
$jar = if ($jdkBin) { Join-Path $jdkBin 'jar.exe' } else { 'jar' }
& $jar --create --file (Join-Path $package 'Main.jar') --main-class Main -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'Creating the application JAR failed.' }
& $jpackage --type app-image --name 'Folder Archiver' --input $package --main-class Main --main-jar Main.jar --dest $dist --java-options '-Dfile.encoding=UTF-8'
if ($LASTEXITCODE -ne 0) { throw 'Portable app-image packaging failed.' }
Write-Host "Portable app created at: $appImage"
