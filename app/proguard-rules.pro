# Keep WorkManager / Room generated database implementation constructor
-keep class androidx.work.impl.WorkDatabase_Impl {
    <init>();
}

# Keep ViewModel no-arg constructors instantiated reflectively by viewModel()
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>();
}
