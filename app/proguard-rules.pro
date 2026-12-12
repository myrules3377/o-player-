# Keep annotations and generic signatures used by AndroidX and Room.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class androidx.room.** { *; }
-dontwarn javax.annotation.**
