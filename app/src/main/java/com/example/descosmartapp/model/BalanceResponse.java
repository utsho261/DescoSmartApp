package com.example.descosmartapp.model;

import androidx.annotation.Keep;

@Keep
public class BalanceResponse {
    public Balance data;

    @Keep
    public static class Balance {
        public String accountNo;
        public String meterNo;
        public double balance;
        public double currentMonthConsumption;
        public String readingTime;
    }
}
