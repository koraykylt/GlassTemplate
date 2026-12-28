# Keep ML Kit GenAI Prompt (Gemini Nano / AICore) classes and reflective constructors intact.
-keep class com.google.mlkit.genai.** { *; }
-keep class com.google.mlkit.common.** { *; }
-keepclassmembers class * extends com.google.android.gms.internal.mlkit_genai_prompt.zzbes {
  <fields>;
}
-keep class com.google.android.gms.internal.mlkit_genai_prompt.** { *; }
-dontwarn com.google.mlkit.genai.**