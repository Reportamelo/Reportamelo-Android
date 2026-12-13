# Room databases are instantiated by reflection (Class.getDeclaredConstructor().newInstance()).
# room-runtime 2.6.1 (pulled in by WorkManager 2.7.0 via play-services-ads) only ships
# `-keep class * extends androidx.room.RoomDatabase`, which in R8 full mode keeps the class
# but not its no-arg constructor. Without this rule the release build crashes at startup:
#   NoSuchMethodException: androidx.work.impl.WorkDatabase_Impl.<init> []
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
