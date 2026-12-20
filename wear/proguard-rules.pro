# Keep kotlinx.serialization models & serializers used across DataStore & Wearable sync
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.prayertimes.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.prayertimes.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.prayertimes.core.data.acju.** {
    *** Companion;
}
-keepclasseswithmembers class com.prayertimes.core.data.acju.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Wear OS services & receivers declared in AndroidManifest.xml
-keep class com.prayertimes.wear.complications.*Service { *; }
-keep class com.prayertimes.wear.tile.PrayerTileService { *; }
-keep class com.prayertimes.wear.sync.WearDataSyncService { *; }
-keep class com.prayertimes.wear.alarm.*Receiver { *; }
