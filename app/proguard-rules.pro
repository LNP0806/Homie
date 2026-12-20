# Keep Firestore model classes from obfuscation
-keep class com.homie.app.core.model.** { *; }
-keep class com.homie.app.feature.identity.data.BlockedUser { *; }
-keep class com.homie.app.feature.admin.data.** { *; }
-keep class com.homie.app.feature.coliving.data.** { *; }

# WebRTC (1-1 calls): the native library looks these classes up by name through JNI
-keep class org.webrtc.** { *; }
