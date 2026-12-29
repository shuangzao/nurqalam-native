# Sentry: jangan strip/obfuscate entry point SDK
-keep class io.sentry.** { *; }
-dontwarn io.sentry.**
