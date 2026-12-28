# Keep Readium & Kotlinx Serialization models
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class app.vellum.reader.core.model.**$$serializer { *; }
-keepclassmembers class app.vellum.reader.core.model.** { *** Companion; }
-dontwarn org.readium.**
-keep class org.readium.r2.navigator.** { *; }
-keep class org.readium.r2.shared.publication.Locator { *; }
