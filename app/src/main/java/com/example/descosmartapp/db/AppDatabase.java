package com.example.descosmartapp.db;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {MeterProfile.class}, version = 1, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    // DESIGN PATTERN: SINGLETON
    // Why: Only ONE database object exists for the whole app. This saves memory and keeps data safe.
    // Runtime: It checks if an object exists. If not, it creates one. If yes, it gives you the same one.
    private static volatile AppDatabase instance;

    public abstract MeterDao meterDao();

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, "desco_db").fallbackToDestructiveMigration().build();
                }
            }
        }
        return instance;
    }
}
