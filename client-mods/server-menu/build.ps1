param([string]$Common = "$env:APPDATA\.alicegameland\common")
$ErrorActionPreference = 'Stop'
$lib = Join-Path $Common libraries
$version = '26.2.0.60'
$patched = "$lib\net\neoforged\minecraft-client-patched\$version\minecraft-client-patched-$version.jar"
$neo = "$lib\net\neoforged\neoforge\$version\neoforge-$version-universal.jar"
$dependencies = Get-ChildItem $lib -Filter *.jar -Recurse | Where-Object { $_.Name -match '^(sponge-mixin-0.17.4|asm-|mergetool-|loader-11|bus-8|joml-|authlib-|brigadier-|guava-|slf4j-api-|gson-|datafixerupper-|fastutil-|commons-lang3-|annotations-|jspecify-|netty-|logging-|lwjgl-)' }
$servers = (Get-Content "$PSScriptRoot/../../distribution.json" -Raw -Encoding UTF8 | ConvertFrom-Json).servers
$work = New-Item -ItemType Directory "$PSScriptRoot/build/$([guid]::NewGuid())"
foreach ($platform in 'neo','fabric') {
    $classes = New-Item -ItemType Directory "$work/$platform"
    $base = if ($platform -eq 'neo') { @($patched, $neo) } else { @("$Common/versions/26.3/26.3.jar") }
    $cp = (@($base) + $dependencies.FullName) -join ';'
    $sources = @((Get-ChildItem "$PSScriptRoot/$platform/*.java").FullName)
    $sources += (Get-ChildItem "$PSScriptRoot/src/*.java").FullName
    javac --release 25 -encoding UTF-8 -proc:none -cp $cp -d $classes.FullName @sources
    if ($LASTEXITCODE) { throw "Compilation failed for $platform" }
    if ($platform -eq 'neo') {
        Copy-Item "$PSScriptRoot/neo/META-INF" $classes.FullName -Recurse
    } else {
        Copy-Item "$PSScriptRoot/fabric/resources/*" $classes.FullName
    }
}
foreach ($server in $servers) {
    $id = $server.id
    $platform = switch ($server.minecraftVersion) {
        '26.2' { 'neo' }
        '26.3' { 'fabric' }
        default { throw "Unsupported version for $id" }
    }
    $assets = New-Item -ItemType Directory -Force "$work/$id/assets/alicemenu/textures"
    Copy-Item "$PSScriptRoot/cards/$id.png" "$assets/card.png"
    foreach ($png in @('card.png') + (Get-ChildItem "$PSScriptRoot/resources/assets/alicemenu/textures/*.png").Name) {
        [IO.File]::WriteAllText("$assets/$png.mcmeta", '{"texture":{"blur":true,"clamp":true}}')
    }
    $name = $server.name.Replace('다이아몬드 대결', '다이아 대결')
    [IO.File]::WriteAllLines("$work/$id/alice-server.txt", [string[]]@($name, $server.address))
    if (Test-Path "$PSScriptRoot/packs/$id.txt") {
        Copy-Item "$PSScriptRoot/packs/$id.txt" "$work/$id/alice-pack.txt"
    }
    jar --create --file "$PSScriptRoot/build/$id-menu.jar" -C "$work/$platform" . -C "$PSScriptRoot/resources" . -C "$work/$id" .
    if ($LASTEXITCODE) { throw "Packaging failed for $id" }
}
