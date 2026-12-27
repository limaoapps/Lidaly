# Lidaly Release ProGuard / R8 Rules
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# Preserve Firestore data models and enums deserialized via reflection
-keep class com.example.data.** { *; }
-keepclassmembers class com.example.data.** { *; }

# Preserve Moshi codegen & ViaCEP models
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}

# Google Play Billing
-keep class com.android.billingclient.api.** { *; }

# Preserve line numbers in crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
