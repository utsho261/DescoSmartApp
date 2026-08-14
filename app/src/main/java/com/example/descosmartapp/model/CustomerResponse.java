package com.example.descosmartapp.model;

import androidx.annotation.Keep;
import com.google.gson.annotations.SerializedName;

@Keep
public class CustomerResponse {
    public Customer data;

    @Keep
    public static class Customer {
        public String accountNo;
        public String meterNo;
        public String customerName;
        public String contactNo;
        public String installationAddress;
        public String feederName;
        public String phaseType;
        @SerializedName(value = "SDName", alternate = {"sdName", "sDName", "salesDistributionName", "officeName"}) public String SDName;
    }
}
