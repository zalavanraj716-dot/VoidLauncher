# Keep launcher classes & reflection helpers; let AndroidX/Compose/MLKit consumer rules handle their own keeps
-keep class com.vanraj.voidlauncher.** { *; }
-keep class kotlin.Metadata { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn **
-ignorewarnings
