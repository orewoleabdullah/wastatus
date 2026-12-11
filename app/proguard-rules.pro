# Media3 uses reflection for decoder and media source implementations.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil video thumbnails use generated decoder/mapper implementations.
-keep class coil.decode.** { *; }
-keep class coil.fetch.** { *; }
-keep class coil.request.** { *; }

# Preserve SAF document metadata and Android framework callbacks.
-keep class androidx.documentfile.provider.DocumentFile { *; }
-keep class androidx.core.content.FileProvider { *; }
