# Add project specific ProGuard rules here.
# Keep Moshi adapters
-keep class com.notionnotes.data.model.** { *; }
-keepclassmembers class com.notionnotes.data.model.** { *; }

# Keep Retrofit interfaces
-keep,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
