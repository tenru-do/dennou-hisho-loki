param([switch]$BuildDeviceDriver)
$ErrorActionPreference='Stop'
$root=Split-Path $PSScriptRoot -Parent
$build=Join-Path $root '.build-input-tests'
$jdk='C:/Program Files/Android/Android Studio/jbr/bin'
New-Item -ItemType Directory -Force $build | Out-Null
function Assert-Exit {if($LASTEXITCODE -ne 0){throw "Input test build failed: $LASTEXITCODE"}}
& "$jdk/javac.exe" -encoding UTF-8 -d $build "$root/input-app/src/com/example/lokiinput/Wire.java" "$root/input-app/src/com/example/lokiinput/LocalKeys.java" "$root/input-app/src/com/example/lokiinput/PasswordDraftTarget.java" "$PSScriptRoot/input-tests/WireTest.java" "$PSScriptRoot/input-tests/LocalKeysTest.java" "$PSScriptRoot/input-tests/PasswordDraftTargetTest.java"
Assert-Exit
& "$jdk/java.exe" -cp $build com.example.lokiinput.WireTest
Assert-Exit
& "$jdk/java.exe" -cp $build com.example.lokiinput.LocalKeysTest
Assert-Exit
& "$jdk/java.exe" -cp $build com.example.lokiinput.PasswordDraftTargetTest
Assert-Exit
if($BuildDeviceDriver){
    $sdk=Join-Path $env:LOCALAPPDATA 'Android/Sdk'
    $bt=Join-Path $sdk 'build-tools/37.0.0'
    $api=Join-Path $root '.build-integration/input/android.jar'
    $driver=Join-Path $build 'driver'
    New-Item -ItemType Directory -Force "$driver/classes","$driver/dex","$driver/compiler" | Out-Null
    & "$bt/aapt2.exe" link --manifest "$PSScriptRoot/input-tests/device/AndroidManifest.xml" -I $api -o "$driver/unsigned.apk"
    Assert-Exit
    & "$jdk/javac.exe" -encoding UTF-8 -d "$driver/compiler" "$PSScriptRoot/CompileAndroid.java"
    Assert-Exit
    [IO.File]::WriteAllLines("$driver/sources.txt",[string[]]@("$PSScriptRoot/input-tests/device/src/com/example/lokiinput/tests/InputDriver.java"),[Text.UTF8Encoding]::new($false))
    & "$jdk/java.exe" -cp "$driver/compiler" CompileAndroid $api "$driver/classes" "$driver/sources.txt" "$driver/diagnostics.log"
    Assert-Exit
    & "$jdk/jar.exe" cf "$driver/program.jar" -C "$driver/classes" .
    Assert-Exit
    & "$bt/d8.bat" --lib $api --min-api 28 --output "$driver/dex" "$driver/program.jar"
    Assert-Exit
    & "$jdk/jar.exe" uf "$driver/unsigned.apk" -C "$driver/dex" classes.dex
    Assert-Exit
    & "$bt/zipalign.exe" -f 4 "$driver/unsigned.apk" "$driver/aligned.apk"
    Assert-Exit
    & "$bt/apksigner.bat" sign --ks "$env:USERPROFILE/.android/debug.keystore" --ks-key-alias androiddebugkey --ks-pass pass:android --key-pass pass:android --out "$driver/input-driver.apk" "$driver/aligned.apk"
    Assert-Exit
    & "$bt/apksigner.bat" verify "$driver/input-driver.apk"
    Assert-Exit
    Write-Output "Verified test-only driver: $driver/input-driver.apk"
}
