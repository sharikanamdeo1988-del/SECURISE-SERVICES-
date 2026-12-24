# AtelierFit ProGuard / R8 keep rules for release builds

# Preserve Firestore data models, @DocumentId, @ServerTimestamp, and @IgnoreExtraProperties annotations
-keepattributes Signature,RuntimeVisibleAnnotations,AnnotationDefault
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.** {
    public <init>(...);
    public *;
    private *;
}

# Preserve Firebase Firestore & Auth reflection classes
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Preserve CameraX interfaces
-keep class androidx.camera.** { *; }
