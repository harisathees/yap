#!/bin/bash
# Downloads the build tools into .android-tools/ and checks every file. Safe to run again. By running it you accept the Android SDK licence.
set -e; umask 022; cd "$(dirname "$0")/.."; T=$PWD/.android-tools; mkdir -p "$T"/{dl,libs,build,platform}; cd "$T/dl"
G=https://dl.google.com; M=https://repo1.maven.org/maven2
get() {  # name, checksum, address
    echo "$2  $1" | sha256sum -c --status 2>/dev/null && return
    echo "Downloading $1"; curl -fSL --progress-bar --retry 3 -o "$1.part" "$3"
    echo "$2  $1.part" | sha256sum -c --status || { echo "Wrong checksum for $1. Nothing was installed from it."; rm -f "$1.part"; exit 1; }
    mv "$1.part" "$1"
}
for x in curl unzip python3 javac; do command -v $x >/dev/null || [ $x = javac -a -d "$T/jdk" ] || { echo "Please install $x first"; exit 1; }; done
get build.zip 5993499f3229a021b89f87088c57242aeefaa62316bf3d69da7de40bfd5350f1 $G/android/repository/build-tools_r35.0.1_linux.zip
get platform.zip 0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0 $G/android/repository/platform-35_r02.zip
get r8.jar 68c5da348b57769f0b4e8039336653a1c727cda5b82e78bce0a27ca70cf0eefb $G/dl/android/maven2/com/android/tools/r8/9.7.0-alpha04/r8-9.7.0-alpha04.jar
get conscrypt.aar ac0f6c1b6ae6625603b8f68bb1dd5b9120115d97f2428e98679bf97c3e520551 $M/org/conscrypt/conscrypt-android/2.10.0/conscrypt-android-2.10.0.aar
get okhttp.jar b1050081b14bb7a3a7e55a4d3ef01b5dcfabc453b4573a4fc019767191d5f4e0 $M/com/squareup/okhttp3/okhttp/4.12.0/okhttp-4.12.0.jar
get okio.jar 67543f0736fc422ae927ed0e504b98bc5e269fda0d3500579337cb713da28412 $M/com/squareup/okio/okio-jvm/3.6.0/okio-jvm-3.6.0.jar
get kotlin-stdlib.jar 55e989c512b80907799f854309f3bc7782c5b3d13932442d0379d5c472711504 $M/org/jetbrains/kotlin/kotlin-stdlib/1.9.10/kotlin-stdlib-1.9.10.jar
unzip -qo build.zip -d "$T/build"; unzip -qo platform.zip -d "$T/platform"; unzip -qo conscrypt.aar 'jni/arm*' -d "$T"; unzip -p conscrypt.aar classes.jar > "$T/libs/conscrypt.jar"
cp okhttp.jar okio.jar kotlin-stdlib.jar "$T/libs/"; cp r8.jar "$T/"
echo "Ready. Now run android/build.sh"
