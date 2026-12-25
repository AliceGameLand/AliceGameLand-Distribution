param([string]$Common = "$env:APPDATA\.alicegameland\common")
$ErrorActionPreference = 'Stop'
$lib = Join-Path $Common libraries
$version = '26.2.0.60'
$patched = "$lib\net\neoforged\minecraft-client-patched\$version\minecraft-client-patched-$version.jar"
$neo = "$lib\net\neoforged\neoforge\$version\neoforge-$version-universal.jar"
$dependencies = Get-ChildItem $lib -Filter *.jar -Recurse | Where-Object { $_.Name -match '^(mergetool-|loader-11|bus-8|joml-|authlib-|brigadier-|guava-|slf4j-api-|gson-|datafixerupper-|fastutil-|commons-lang3-|annotations-|jspecify-|netty-|logging-|lwjgl-)' }
$cp = (@($patched, $neo) + $dependencies.FullName) -join ';'
$classes = New-Item -ItemType Directory -Force "$PSScriptRoot/build/classes"
javac --release 25 -encoding UTF-8 -proc:none -cp $cp -d $classes.FullName "$PSScriptRoot/src/MimesisMenu.java"
if ($LASTEXITCODE) { throw 'Compilation failed' }
jar --create --file "$PSScriptRoot/build/AliceMimesisMenu.jar" -C $classes.FullName . -C "$PSScriptRoot/resources" .
if ($LASTEXITCODE) { throw 'Packaging failed' }
