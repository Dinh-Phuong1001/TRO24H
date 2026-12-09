# Keep Retrofit / Gson / Room data models
-keep class com.unistay.android.domain.model.** { *; }
-keep class com.unistay.android.data.remote.api.** { *; }

# Keep Osmdroid OpenStreetMap classes
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**
