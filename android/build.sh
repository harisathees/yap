#!/bin/bash
# Build receptionist.apk with the tools in .android-tools (no Gradle).
set -e; cd "$(dirname "$0")"; T=$PWD/../.android-tools; B=$T/build/android-15; J=$T/platform/android-35/android.jar; O=$T/out
[ -d "$T/build" ] || { echo "Run android/get-tools.sh first"; exit 1; }
[ -d "$T/jdk" ] && export JAVA_HOME=$T/jdk PATH=$T/jdk/bin:$PATH; export JNI=$T/jni  # otherwise uses the Java on your computer
 rm -rf "$O"; mkdir -p "$O"/{gen,cls,dex}
L=$(ls "$T"/libs/*.jar)
"$B/aapt2" compile --dir res -o "$O/res.zip"
"$B/aapt2" link -o "$O/raw.apk" -I "$J" --manifest AndroidManifest.xml --java "$O/gen" -A assets --min-sdk-version 33 --target-sdk-version 33 "$O/res.zip"
javac -nowarn --release 11 -cp "$J:$(echo $L | tr ' ' :)" -d "$O/cls" $(find src "$O/gen" -name '*.java')
java -Xmx900m -cp "$T/r8.jar" com.android.tools.r8.R8 --release --min-api 33 --pg-conf shrink.pro --lib "$J" --output "$O/dex" $(find "$O/cls" -name '*.class') $L
python3 -I -c 'import sys,zipfile,os; z=zipfile.ZipFile(sys.argv[1],"a",zipfile.ZIP_DEFLATED); [z.write(f,os.path.basename(f)) for f in sys.argv[2:]]; [z.write(f,"lib/"+"/".join(f.split("/")[-2:])) for f in __import__("glob").glob(os.environ["JNI"]+"/arm*/*.so")]; z.close()' "$O/raw.apk" "$O"/dex/classes*.dex; "$B/zipalign" -f 4 "$O/raw.apk" "$O/receptionist.apk"
K=$T/sign.keystore; [ -e "$K" ] || keytool -genkeypair -keystore "$K" -storepass android -alias k -keyalg RSA -keysize 2048 -validity 20000 -dname CN=receptionist 2>/dev/null
"$B/apksigner" sign --ks "$K" --ks-pass pass:android "$O/receptionist.apk"; ls -l "$O/receptionist.apk"
