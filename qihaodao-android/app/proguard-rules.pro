# ---- Kotlinx Serialization ----
# 注意：这几条是让 release 包能正常解析接口数据的关键，删了会变成「能装但一打开就报解析失败」
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.qihaodao.xdnmb.**$$serializer { *; }
-keepclassmembers class com.qihaodao.xdnmb.** {
    *** Companion;
}
-keepclasseswithmembers class com.qihaodao.xdnmb.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# 数据模型字段一律保留，避免混淆后序列化对不上
-keep class com.qihaodao.xdnmb.data.model.** { *; }
-keepclassmembers enum * { *; }

# ---- OkHttp ----
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# ---- Coil ----
-dontwarn coil.**

# ---- ZXing ----
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**
-keep class com.journeyapps.barcodescanner.** { *; }

