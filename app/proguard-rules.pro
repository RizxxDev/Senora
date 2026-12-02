# Keep annotations & generics for Kotlinx Serialization, Room, Hilt, and Media3
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations

# NewPipeExtractor + Rhino JS engine + Jsoup + Nanojson + Protobuf
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class com.grack.nanojson.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn org.schabi.newpipe.**
-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn com.google.protobuf.**
-dontwarn java.awt.**
-dontwarn javax.swing.**
-dontwarn org.w3c.dom.**
-dontwarn javax.xml.**
-dontwarn org.slf4j.**

# Media3 reflection-loaded MediaSource factories (HLS, DASH) & Extractors
-keep class androidx.media3.exoplayer.hls.HlsMediaSource$Factory { *; }
-keep class androidx.media3.exoplayer.dash.DashMediaSource$Factory { *; }
-keep class androidx.media3.extractor.** { *; }

# Kotlinx Serialization models (Backup .zip, Room JSON fields, LRCLIB responses)
-keepclassmembers class com.sonara.music.** {
    *** Companion;
}
-keepclasseswithmembers class com.sonara.music.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.sonara.music.data.local.**$$serializer { *; }
-keep,includedescriptorclasses class com.sonara.music.data.lyrics.**$$serializer { *; }
-keep,includedescriptorclasses class com.sonara.music.domain.model.**$$serializer { *; }
-keep class com.sonara.music.data.local.backup.** { *; }
-keep class com.sonara.music.data.local.db.** { *; }
-keep class com.sonara.music.data.local.SonaraSettings { *; }
-keep class com.sonara.music.data.local.AppThemeMode { *; }
-keep class com.sonara.music.data.local.AppFontStyle { *; }
-keep class com.sonara.music.domain.model.** { *; }
-keep class com.sonara.music.data.lyrics.LrcLibResponse { *; }

# Keep Media3 / OkHttp optional reflection safe
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
