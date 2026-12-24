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

# Keep Wearable listener & broadcast receivers
-keep class com.prayertimes.mobile.sync.PhoneWearListenerService { *; }
-keep class com.prayertimes.mobile.alarm.*Receiver { *; }
-keep class com.prayertimes.mobile.widget.PrayerTimesWidgetProvider { *; }
