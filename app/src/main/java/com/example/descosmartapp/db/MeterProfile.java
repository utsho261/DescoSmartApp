package com.example.descosmartapp.db;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "meters")
public class MeterProfile {
    @PrimaryKey(autoGenerate = true) public int id;
    public String label;
    public String accountNo;
    public String meterNo;
    public double lowBalanceThreshold;
    public boolean isActive;
    public long createdAt = System.currentTimeMillis();
    public String meterState; // Kept only for Room v1 schema compatibility.
}
