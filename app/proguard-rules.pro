# Proguard rules — phase 0 placeholder (minSdk 26, debug builds not minified)
# Keep Room entities
-keep class org.codeforgelabs.pdfworkspace.core.database.** { *; }
# Keep Kotlin metadata
-keepattributes *Annotation*, Signature, Exception

