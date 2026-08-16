package com.example.descosmartapp.db;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;
import java.util.List;

// DESIGN PATTERN: DAO (Database Manager)
// Why: It keeps all database commands (like save or delete) in one place so the rest of the code stays clean.
// Runtime: Room auto-generates the real code for these commands for us.
@Dao
public interface MeterDao {
    @Insert long insert(MeterProfile meter);
    @Update void update(MeterProfile meter);
    @Delete void delete(MeterProfile meter);
    @Query("SELECT * FROM meters ORDER BY createdAt ASC") List<MeterProfile> getAllMeters();
    @Query("SELECT * FROM meters WHERE isActive = 1 LIMIT 1") MeterProfile getActiveMeter();
    @Query("SELECT * FROM meters ORDER BY createdAt ASC LIMIT 1") MeterProfile getFirstMeter();
    @Query("SELECT * FROM meters WHERE accountNo = :accountNo OR meterNo = :meterNo LIMIT 1") MeterProfile findDuplicate(String accountNo, String meterNo);
    @Query("UPDATE meters SET isActive = 0") void deactivateAll();
    @Query("UPDATE meters SET isActive = 1 WHERE id = :id") void setActive(int id);
    @Query("SELECT COUNT(*) FROM meters") int getCount();

    @Transaction
    default void activateMeter(int id) {
        deactivateAll();
        setActive(id);
    }

    @Transaction
    default void deleteAndKeepOneActive(MeterProfile meter) {
        boolean deletedWasActive = meter.isActive;
        delete(meter);
        if (deletedWasActive) {
            MeterProfile first = getFirstMeter();
            if (first != null) {
                activateMeter(first.id);
            }
        }
    }
}
