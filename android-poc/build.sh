#!/bin/bash
# Build callprobe.jar. usage: JAVA_BIN=/path/to/jdk/bin R8=/path/to/r8.jar build.sh OUTDIR
set -e; cd "$(dirname "$0")"; O=$1; rm -rf "$O/stubs" "$O/app"; mkdir -p "$O/stubs" "$O/app"
"$JAVA_BIN/javac" --release 11 -d "$O/stubs" $(find stubs -name '*.java')
"$JAVA_BIN/javac" --release 11 -cp "$O/stubs" -d "$O/app" src/*.java
"$JAVA_BIN/java" -cp "$R8" com.android.tools.r8.D8 --min-api 33 --classpath "$O/stubs" --output "$O/callprobe.jar" "$O"/app/*.class
