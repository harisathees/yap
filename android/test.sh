#!/bin/bash
# Laptop tests for the app's own logic. usage: android/test.sh SPEECH.wav   (16 kHz mono speech)
[ -f "$1" ] || { echo "usage: android/test.sh SPEECH.wav"; exit 1; }; W=$(realpath "$1")
cd "$(dirname "$0")"; [ -d ../.android-tools/jdk ] && PATH=$PWD/../.android-tools/jdk/bin:$PATH; O=$(mktemp -d); trap 'rm -rf "$O"' EXIT; J=src/com/hari/receptionist
javac -d "$O" $J/{Endpointer,Recorder,BusySound,Spake2,AdbKey,Lines,Search,UpdateRule,PlanRule}.java test/*.java || exit 1
adb keygen "$O/k" 2>/dev/null; bad=0
for t in "EndpointerTest $W" "BusySoundTest $W" "RecorderTest" "LinesTest" "SearchTest" "UpdateRuleTest" "PlanRuleTest" "Spake2Test" "AdbKeyTest $O/k $O/k.pub"; do java -cp "$O" com.hari.receptionist.$t || bad=1; done
[ $bad = 0 ] && echo "ALL PASSED" || echo "SOME FAILED"; exit $bad
