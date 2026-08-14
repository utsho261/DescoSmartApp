package com.example.descosmartapp.model;

import androidx.annotation.Keep;
import com.google.gson.annotations.SerializedName;
import java.util.List;

@Keep
public class RechargeResponse {
    @SerializedName(value = "data", alternate = {"rechargeList", "list", "records", "history"}) public List<RechargeRecord> data;

    @Keep
    public static class RechargeRecord {
        public String meterNo;
        @SerializedName(value = "totalAmount", alternate = {"amount", "rechargeAmount", "taka", "rechargeTaka", "rechargeAmountBDT", "totalTaka"}) public double amount;
        @SerializedName(value = "rechargeDate", alternate = {"rechargeTime", "transactionDate", "date", "rechargeDatetime", "rechargeDateTime", "txnDate"}) public String rechargeDate;
        @SerializedName(value = "orderID", alternate = {"orderId", "orderNo", "transactionId", "txnId", "txnNo", "transId", "refNo", "referenceNo", "reference", "trxId"}) public String transactionId;
        @SerializedName(value = "rechargeOperator", alternate = {"paymentMode", "mode", "payMode", "paymentType", "channel", "paymentChannel", "medium"}) public String paymentMode;
        @SerializedName(value = "energyAmount", alternate = {"energyUnit", "unit", "kwhAmount", "energy", "consumedUnit", "kwh", "energyKwh"}) public double energyAmount;
    }
}
