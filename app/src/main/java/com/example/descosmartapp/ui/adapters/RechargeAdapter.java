package com.example.descosmartapp.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.descosmartapp.databinding.ItemRechargeBinding;
import com.example.descosmartapp.model.RechargeResponse;
import java.util.List;
import java.util.Locale;

// DESIGN PATTERN: ADAPTER
// Why: Converts RechargeRecord model objects into RecyclerView item views without changing the model or RecyclerView.
public class RechargeAdapter extends RecyclerView.Adapter<RechargeAdapter.VH> {
    private final List<RechargeResponse.RechargeRecord> records;

    public RechargeAdapter(List<RechargeResponse.RechargeRecord> records) {
        this.records = records;
    }

    // DESIGN PATTERN: TEMPLATE METHOD (RecyclerView rendering lifecycle)
    // Why: RecyclerView.Adapter defines the list-rendering algorithm and calls these overridden methods as customizable steps.
    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemRechargeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull VH holder, int position) {
        RechargeResponse.RechargeRecord record = records.get(position);
        holder.binding.tvRechargeDate.setText(record.rechargeDate == null ? "N/A" : record.rechargeDate.replace("T", " ").split("\\.")[0]);
        holder.binding.tvRechargeAmount.setText(String.format(Locale.ENGLISH, "BDT %.0f", record.amount));
        String mode = record.paymentMode == null ? "" : record.paymentMode;
        holder.binding.tvRechargeMode.setText(record.energyAmount > 0 ? String.format(Locale.ENGLISH, "%.2f kWh  |  %s", record.energyAmount, mode) : mode);
        holder.binding.tvRechargeTxn.setText(record.transactionId == null || record.transactionId.isEmpty() ? "" : "TXN: " + record.transactionId);
    }

    @Override public int getItemCount() {
        return records.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemRechargeBinding binding;
        VH(ItemRechargeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
