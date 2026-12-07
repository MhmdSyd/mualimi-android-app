# Hilt, Compose and Room ship consumer rules. Add project-specific rules here.

# Gson reads the generic Map type token used for settings preferences.
-keepattributes Signature
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.google.gson.reflect.TypeToken
