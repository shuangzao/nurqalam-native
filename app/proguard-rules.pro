# Sentry + Clarity: jangan strip/obfuscate entry point SDK
-keep class io.sentry.** { *; }
-keep class com.microsoft.clarity.** { *; }
-dontwarn io.sentry.**
-dontwarn com.microsoft.clarity.**
