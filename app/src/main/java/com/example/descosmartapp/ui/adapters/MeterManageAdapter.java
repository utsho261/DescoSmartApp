package com.example.descosmartapp.ui.adapters;

import android.content.Context;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;
import com.example.descosmartapp.databinding.ItemMeterManageBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.worker.WorkScheduler;
import java.util.List;
import java.util.Locale;

// DESIGN PATTERN: ADAPTER (Translator)
// Why: It takes raw data from the database and turns it into a list that you can see on the screen.
public class MeterManageAdapter extends RecyclerView.Adapter<MeterManageAdapter.VH> {
    private final List<MeterProfile> meters;
    private final Context context;
    private final AppDatabase db;
    private final Runnable onRefresh;

    public MeterManageAdapter(List<MeterProfile> meters, Context context, AppDatabase db, Runnable onRefresh) {
        this.meters = meters;
        this.context = context;
        this.db = db;
        this.onRefresh = onRefresh;
    }

    @NonNull @Override public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(ItemMeterManageBinding.inflate(LayoutInflater.from(context), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull VH holder, int position) {
        MeterProfile meter = meters.get(position);
        holder.binding.tvMeterLabel.setText(meter.label);
        holder.binding.tvMeterAccount.setText("Account: " + meter.accountNo);
        holder.binding.tvMeterThreshold.setText(String.format(Locale.ENGLISH, "BDT %.0f", meter.lowBalanceThreshold));
        holder.binding.tvMeterActive.setText(meter.isActive ? "Active" : "");
        holder.binding.tvMeterActive.setVisibility(meter.isActive ? View.VISIBLE : View.GONE);
        holder.binding.btnMeterRename.setOnClickListener(view -> showRenameDialog(meter));
        holder.binding.btnMeterThreshold.setOnClickListener(view -> showThresholdDialog(meter));
        holder.binding.btnMeterDelete.setOnClickListener(view -> confirmDelete(meter));
    }

    @Override public int getItemCount() {
        return meters.size();
    }

    private void showRenameDialog(MeterProfile meter) {
        EditText input = new EditText(context);
        input.setText(meter.label);
        input.setSingleLine();
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle("Rename Meter").setView(input).setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            String newLabel = input.getText().toString().trim();
            if (newLabel.isEmpty()) {
                input.setError("Enter a meter name");
                return;
            }
            DbExecutor.query(() -> {
                meter.label = newLabel;
                db.meterDao().update(meter);
                return true;
            }, result -> {
                if (isContextAlive()) dialog.dismiss();
                refresh();
            }, error -> { if (isContextAlive()) Toast.makeText(context, "Could not rename the meter.", Toast.LENGTH_LONG).show(); });
        }));
        dialog.show();
    }

    private void showThresholdDialog(MeterProfile meter) {
        EditText input = new EditText(context);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setText(String.valueOf(meter.lowBalanceThreshold));
        input.setHint("e.g. 200");
        AlertDialog dialog = new AlertDialog.Builder(context).setTitle("Low-Balance Alert Limit (BDT)").setMessage("You will be alerted when the balance reaches this amount or lower.").setView(input).setPositiveButton("Save", null).setNegativeButton("Cancel", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            double value;
            try {
                value = Double.parseDouble(input.getText().toString().trim());
                if (value < 0) {
                    throw new NumberFormatException();
                }
            } catch (NumberFormatException error) {
                input.setError("Enter a valid amount");
                return;
            }
            double threshold = value;
            DbExecutor.query(() -> {
                meter.lowBalanceThreshold = threshold;
                db.meterDao().update(meter);
                return true;
            }, result -> {
                if (isContextAlive()) dialog.dismiss();
                WorkScheduler.scheduleAll(context);
                if (isContextAlive()) Toast.makeText(context, String.format(Locale.ENGLISH, "Alert limit updated: BDT %.0f", threshold), Toast.LENGTH_SHORT).show();
                refresh();
            }, error -> { if (isContextAlive()) Toast.makeText(context, "Could not update the alert limit.", Toast.LENGTH_LONG).show(); });
        }));
        dialog.show();
    }

    private void confirmDelete(MeterProfile meter) {
        new AlertDialog.Builder(context).setTitle("Delete Meter?").setMessage("\"" + meter.label + "\" will be deleted. Continue?").setPositiveButton("Delete", (dialog, which) -> DbExecutor.query(() -> {
            db.meterDao().deleteAndKeepOneActive(meter);
            return db.meterDao().getCount();
        }, count -> {
            context.getSharedPreferences("balance_alert_state", Context.MODE_PRIVATE).edit().remove("low_" + meter.id).apply();
            WorkScheduler.scheduleAll(context);
            refresh();
        }, error -> { if (isContextAlive()) Toast.makeText(context, "Could not delete the meter.", Toast.LENGTH_LONG).show(); })).setNegativeButton("Cancel", null).show();
    }

    private void refresh() {
        if (onRefresh != null) {
            onRefresh.run();
        }
    }

    private boolean isContextAlive() {
        if (context instanceof android.app.Activity) {
            android.app.Activity activity = (android.app.Activity) context;
            return !activity.isFinishing() && !activity.isDestroyed();
        }
        return true;
    }

    static class VH extends RecyclerView.ViewHolder {
        final ItemMeterManageBinding binding;
        VH(ItemMeterManageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
