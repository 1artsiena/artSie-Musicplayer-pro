# Keep Android entrypoints, ViewModels, and WorkManager workers instantiated via reflection
-keep class com.example.ArtSieApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.player.PlaybackService { *; }
-keep class com.example.data.local.MusicScanWorker { *; }
-keep class * extends androidx.lifecycle.AndroidViewModel {
  public <init>(android.app.Application);
}
-keep class * extends androidx.lifecycle.ViewModel {
  public <init>();
}

# Keep Room database, entities, DAOs, and generated implementations
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.local.MusicDatabase_Impl { *; }
-keep class com.example.data.local.MusicDao_Impl { *; }

# Keep Media3 / AudioSink and immutable model classes referenced cleanly
-keep class com.example.player.SpectrumAudioSink { *; }
-keep class com.example.model.** { *; }

