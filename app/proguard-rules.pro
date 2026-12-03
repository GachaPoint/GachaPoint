-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

-keep class ru.menshovanton.gachapoint.domain.models.** { *; }
-keep class ru.menshovanton.gachapoint.domain.enums.** { *; }

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
