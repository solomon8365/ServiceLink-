# Keep Gson model classes and SerializedName fields
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.servicelink.app.models.** { *; }

# Keep Retrofit service interfaces and generic signatures
-keep interface com.servicelink.app.network.ApiService { *; }
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
