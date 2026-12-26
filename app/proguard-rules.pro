-keepattributes Signature
-keepattributes *Annotation*
-keepattributes SourceFile,LineNumberTable

-keep class ru.menshovanton.gachapoint.domain.models.** { *; }
-keep class ru.menshovanton.gachapoint.domain.enums.** { *; }
-keep class ru.menshovanton.gachapoint.ui.fragment.home.HomeViewModel$DailyChecklistItem { *; }

-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
