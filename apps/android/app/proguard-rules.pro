# LiteRT-LM looks these classes up from JNI. R8 must not rename or strip
# them, or a release build closes the app the moment chat loads the model.
-keep class com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** {
    native <methods>;
}
