# Правила R8 для release-сборки приложения.

# Tracer SDK: опциональные зависимости, отсутствие которых не критично.
-dontwarn ru.ok.tracer.**

# --- Gson ---
# R8 full mode вырезает generic-сигнатуры и неиспользуемые поля, которые
# Gson читает рефлексией.
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken

# Поля с @SerializedName должны пережить шринкинг: имя задано аннотацией,
# но само поле Gson находит рефлексией.
-keepclasseswithmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# --- Retrofit + корутины ---
# Иначе R8 full mode удаляет generic-сигнатуры, по которым Retrofit разбирает
# suspend-функции и тела ответов.
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keepattributes Signature
-keepattributes *Annotation*
