package com.example.descosmartapp.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class MonthlyResponse {
    public List<MonthlyRecord> data;

    public static class MonthlyRecord {
        @SerializedName(value = "month", alternate = {"monthYear"}) public String month;
        @SerializedName(value = "consumedUnit", alternate = {"consumption", "unit", "kwh"}) public double consumption;
        @SerializedName(value = "consumedTaka", alternate = {"amount", "cost", "bdt"}) public double amount;
    }
}
