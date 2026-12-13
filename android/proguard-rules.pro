# libtorrent4j: classes acessadas via JNI/SWIG não podem ser renomeadas nem removidas.
-keep class org.libtorrent4j.** { *; }
-keepclassmembers class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**
