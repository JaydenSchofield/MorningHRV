# Add project specific ProGuard rules here.

# Polar BLE SDK
-keep class com.polar.sdk.** { *; }
-keep class fi.polar.remote.representation.protobuf.** { *; }

# RxJava
-dontwarn io.reactivex.rxjava3.**
-keep class io.reactivex.rxjava3.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Health Connect
-keep class androidx.health.connect.** { *; }

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
