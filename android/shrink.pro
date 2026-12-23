# Drops unused library code. Our own classes are started by name, and Conscrypt is called from native code, so both stay whole.
-dontobfuscate
-keep class com.hari.receptionist.** { *; }
-keep class org.conscrypt.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*,SourceFile,LineNumberTable
-dontwarn **
-ignorewarnings
