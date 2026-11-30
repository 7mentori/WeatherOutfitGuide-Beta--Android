# Release builds currently run with minification disabled (isMinifyEnabled = false).
# If you enable R8, keep kotlinx.serialization models and Retrofit interfaces:
# -keepattributes *Annotation*, InnerClasses
# -keep,includedescriptorclasses class app.weatheroutfit.**$$serializer { *; }
# -keepclassmembers class app.weatheroutfit.** { *** Companion; }
# Strings are looked up dynamically by name (clothing_*), so keep string resources:
# see res/raw/keep.xml
