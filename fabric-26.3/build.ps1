$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$jdk = 'C:/Program Files/Java/jdk-25.0.4.1/bin'
$cache = "$env:USERPROFILE/.gradle/caches"
$modules = "$cache/modules-2/files-2.1"
$game = "$cache/fabric-loom/26.3"
$info = Get-Content "$game/mojang_minecraft_info.json" -Raw | ConvertFrom-Json
$libs = foreach ($library in $info.libraries) {
    $group, $artifact, $version, $classifier = $library.name.Split(':')
    if (!$classifier) {
        Get-ChildItem "$modules/$group/$artifact/$version" -Recurse -Filter "$artifact-$version.jar" -ErrorAction SilentlyContinue
    }
}
$loader = Get-ChildItem "$modules/net.fabricmc/fabric-loader/0.20.1" -Recurse -Filter 'fabric-loader-0.20.1.jar'
$mixin = Get-ChildItem "$modules/net.fabricmc/sponge-mixin" -Recurse -Filter '*.jar' |
    Where-Object Name -NotMatch 'sources' | Sort-Object Name -Descending | Select-Object -First 1
$api = Get-ChildItem "$modules/net.fabricmc.fabric-api" -Recurse -Filter '*.jar' |
    Where-Object Name -Match 'api-base-2.0.6\+fcdff87f5d|key-mapping.*95d|lifecycle.*675d'
$classpath = (@("$game/minecraft-client.jar", $loader.FullName, $mixin.FullName) + $libs.FullName + $api.FullName) -join ';'
$out = New-Item -ItemType Directory -Force 'build/classes'
$sources = Get-ChildItem src/main/java -Recurse -Filter '*.java'
& "$jdk/javac.exe" -proc:none -encoding UTF-8 -cp $classpath -d $out.FullName $sources.FullName
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$jar = 'build/spacetimes-profile-covers-1.0.0+26.3.jar'
& "$jdk/jar.exe" --create --file $jar -C $out.FullName . -C src/main/resources .
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Get-Item $jar | Select-Object FullName,Length
