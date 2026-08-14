package com.example.descosmartapp.model;

import androidx.annotation.Keep;
import com.google.gson.annotations.SerializedName;
import java.util.List;

@Keep
public class MonthlyResponse {
    public List<MonthlyRecord> data;

    @Keep
    public static class MonthlyRecord {
        @SerializedName(value = "month", alternate = {"monthYear"}) public String month;
        @SerializedName(value = "consumedUnit", alternate = {"consumption", "unit", "kwh"}) public double consumption;
        @SerializedName(value = "consumedTaka", alternate = {"amount", "cost", "bdt"}) public double amount;
    }
}
