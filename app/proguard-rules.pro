# kotlinx.serialization keeps its generated serializers via @Serializable companions.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.passlify.gate.** {
    *** Companion;
}
-keepclasseswithmembers class com.passlify.gate.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ML Kit barcode scanning loads model classes reflectively.
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# SQLCipher's JNI layer calls back into these classes by name.
-keep class net.zetetic.database.** { *; }
-dontwarn net.zetetic.database.**
