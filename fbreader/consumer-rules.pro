# JNI-код (libNativeFormats) ищет классы, конструкторы, методы и поля
# org.geometerplus.* по именам через FindClass/GetMethodID/GetFieldID.
# R8 не видит эти ссылки, поэтому пакет нельзя переименовывать или удалять.
-keep class org.geometerplus.** { *; }

# Методы, объявленные как native, вызываются из C++ по JNI-именам.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

-dontwarn org.apache.**
-dontwarn org.spongycastle.**
-dontwarn yuku.ambilwarna.**
