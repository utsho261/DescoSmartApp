package com.example.descosmartapp.ui.fragments;

import android.content.Context;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.descosmartapp.databinding.FragmentHistoryBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.model.RechargeResponse;
import com.example.descosmartapp.service.DescoService;
import com.example.descosmartapp.ui.adapters.RechargeAdapter;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class HistoryFragment extends Fragment {
    private static final String TAG = "HistoryFragment";
    private FragmentHistoryBinding binding;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        Context context = getContext();
        if (context == null) return binding.getRoot();
        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(context));
        DbExecutor.query(() -> AppDatabase.getInstance(context).meterDao().getActiveMeter(), meter -> {
            if (binding == null || !isAdded()) {
                return;
            }
            if (meter == null) {
                showEmpty("No active meter");
            } else {
                fetchHistory(meter.accountNo);
            }
        });
        return binding.getRoot();
    }

    private void fetchHistory(String accountNo) {
        showLoading();
        DescoService.getInstance().fetchRechargeYear(accountNo, result -> {
            if (binding == null) {
                return;
            }
            if (result == null || result.records == null) {
                showEmpty("Failed to load recharge history");
                return;
            }
            Log.d(TAG, "Recharge records: " + result.records.size());
            if (result.records.isEmpty()) {
                showEmpty(result.isComplete() ? "No recharge history found" : "Recharge history could not be loaded completely");
            } else {
                showData(result.records, result.isComplete());
            }
        });
    }

    private void showLoading() {
        binding.progressHistory.setVisibility(View.VISIBLE);
        binding.tvEmpty.setVisibility(View.GONE);
        binding.recyclerHistory.setVisibility(View.GONE);
        binding.tvMonthTotal.setText("Calculating...");
        binding.tvYearTotal.setText("Calculating...");
    }

    private void showData(List<RechargeResponse.RechargeRecord> records, boolean completeData) {
        if (binding == null) return;
        binding.progressHistory.setVisibility(View.GONE);
        binding.tvEmpty.setVisibility(View.GONE);
        if (completeData) {
            computeAndShowTotals(records);
        } else {
            binding.tvMonthTotal.setText("Incomplete");
            binding.tvYearTotal.setText("Incomplete");
            Context context = getContext();
            if (context != null) {
                Toast.makeText(context, "Some recharge data could not be loaded, so totals are hidden.", Toast.LENGTH_LONG).show();
            }
        }
        binding.recyclerHistory.setAdapter(new RechargeAdapter(records));
        binding.recyclerHistory.setVisibility(View.VISIBLE);
    }

    private void showEmpty(String message) {
        binding.progressHistory.setVisibility(View.GONE);
        binding.recyclerHistory.setVisibility(View.GONE);
        binding.tvEmpty.setText(message);
        binding.tvEmpty.setVisibility(View.VISIBLE);
        binding.tvMonthTotal.setText("BDT 0");
        binding.tvYearTotal.setText("BDT 0");
    }

    private void computeAndShowTotals(List<RechargeResponse.RechargeRecord> records) {
        Calendar now = Calendar.getInstance();
        int currentYear = now.get(Calendar.YEAR);
        int currentMonth = now.get(Calendar.MONTH) + 1;
        double monthTotal = 0;
        double yearTotal = 0;
        for (RechargeResponse.RechargeRecord record : records) {
            try {
                if (record.rechargeDate == null) continue;
                String rawDate = record.rechargeDate.replace("T", " ").trim();
                String cleanDate;
                if (rawDate.contains(" ")) {
                    cleanDate = rawDate.split(" ")[0];
                } else {
                    cleanDate = rawDate;
                }
                String[] parts = cleanDate.split("-");
                if (parts.length < 2) {
                    continue;
                }
                int year = Integer.parseInt(parts[0].trim());
                int month = Integer.parseInt(parts[1].trim());
                if (year == currentYear) {
                    yearTotal += record.amount;
                    if (month == currentMonth) {
                        monthTotal += record.amount;
                    }
                }
            } catch (Exception error) {
                Log.w(TAG, "Date parse error: " + record.rechargeDate);
            }
        }
        binding.tvMonthTotal.setText(String.format(Locale.ENGLISH, "BDT %.0f", monthTotal));
        binding.tvYearTotal.setText(String.format(Locale.ENGLISH, "BDT %.0f", yearTotal));
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
