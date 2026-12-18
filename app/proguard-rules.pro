# Keep Firestore model classes from obfuscation
-keep class com.homie.app.core.model.** { *; }

# WebRTC (1-1 calls): the native library looks these classes up by name through JNI
-keep class org.webrtc.** { *; }
