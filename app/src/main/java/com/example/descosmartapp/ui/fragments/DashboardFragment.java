package com.example.descosmartapp.ui.fragments;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.descosmartapp.databinding.FragmentDashboardBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.model.MonthlyResponse;
import com.example.descosmartapp.service.DescoService;
import com.example.descosmartapp.utils.DateRanges;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.ValueFormatter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class DashboardFragment extends Fragment {
    private FragmentDashboardBinding binding;
    private AppDatabase db;
    private MeterProfile activeMeter;
    private List<MonthlyResponse.MonthlyRecord> cachedMonthlyRecords;
    private boolean showBDT;
    private boolean loading;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentDashboardBinding.inflate(inflater, container, false);
        db = AppDatabase.getInstance(requireContext());
        configureChart();
        binding.btnRefresh.setOnClickListener(view -> {
            cachedMonthlyRecords = null;
            loadActiveMeterAndData();
        });
        binding.btnToggleKwh.setOnClickListener(view -> selectChartMode(false));
        binding.btnToggleBdt.setOnClickListener(view -> selectChartMode(true));
        updateToggleUI();
        loadActiveMeterAndData();
        return binding.getRoot();
    }

    private void selectChartMode(boolean bdt) {
        showBDT = bdt;
        updateToggleUI();
        if (cachedMonthlyRecords != null) {
            renderChart(cachedMonthlyRecords);
        }
    }

    private void loadActiveMeterAndData() {
        if (binding == null) {
            return;
        }
        DbExecutor.query(() -> db.meterDao().getActiveMeter(), meter -> {
            if (binding == null || !isAdded()) {
                return;
            }
            activeMeter = meter;
            if (meter == null) {
                renderNoMeter();
            } else {
                loadAll();
            }
        });
    }

    private void renderNoMeter() {
        setLoading(false);
        binding.tvName.setText("No active meter");
        binding.tvAccount.setText("Account: —");
        binding.tvMeter.setText("Meter: —");
        binding.tvPhone.setText("Phone: —");
        binding.tvAddress.setText("Address: —");
        binding.tvFeeder.setText("Feeder: —");
        binding.tvPhase.setText("Phase: —");
        binding.tvBalance.setText("BDT —");
        binding.tvUsage.setText("BDT —");
        binding.tvReading.setText("Last updated: —");
        binding.tvEstBill.setText("BDT —");
        binding.tvStateLabel.setText("No data");
        binding.tvStateLabel.setTextColor(Color.parseColor("#757575"));
        binding.cardAlert.setVisibility(View.GONE);
        binding.cardSuggest.setVisibility(View.GONE);
        showChartEmpty();
    }

    private void updateToggleUI() {
        if (binding == null) {
            return;
        }
        int selected = Color.parseColor("#0B57D0");
        int unselected = Color.parseColor("#E8F0FE");
        binding.btnToggleKwh.setBackgroundTintList(ColorStateList.valueOf(showBDT ? unselected : selected));
        binding.btnToggleKwh.setTextColor(showBDT ? selected : Color.WHITE);
        binding.btnToggleBdt.setBackgroundTintList(ColorStateList.valueOf(showBDT ? selected : unselected));
        binding.btnToggleBdt.setTextColor(showBDT ? Color.WHITE : selected);
        binding.tvChartTitle.setText(showBDT ? "Monthly Cost (BDT)" : "Monthly Usage (kWh)");
    }

    private void loadAll() {
        if (loading || activeMeter == null) {
            if (activeMeter == null) renderNoMeter();
            return;
        }
        setLoading(true);
        binding.cardAlert.setVisibility(View.GONE);
        binding.cardSuggest.setVisibility(View.GONE);
        binding.tvChartEmpty.setVisibility(View.GONE);
        DescoService.getInstance().fetchCustomerAndBalance(activeMeter.accountNo, result -> {
            if (binding == null) {
                return;
            }
            setLoading(false);
            if (result == null) {
                renderNoBalance();
                return;
            }
            updateUI(DescoService.toUiModel(result.customer, result.balance), result.balance != null);
        });
        loadMonthlyChart();
    }

    private void setLoading(boolean value) {
        loading = value;
        if (binding == null) {
            return;
        }
        binding.progressDash.setVisibility(value ? View.VISIBLE : View.GONE);
        binding.btnRefresh.setEnabled(!value);
    }

    private double calculateEstimatedMonthlyBill(double usedBDTSoFar) {
        Calendar calendar = Calendar.getInstance();
        int elapsedDays = Math.max(1, calendar.get(Calendar.DAY_OF_MONTH));
        return Math.round((usedBDTSoFar / elapsedDays) * calendar.getActualMaximum(Calendar.DAY_OF_MONTH) * 100.0) / 100.0;
    }

    private void updateUI(DescoService.CustomerModel model, boolean hasBalance) {
        if (activeMeter != null) {
            if ("N/A".equals(model.accountNo)) {
                model.accountNo = activeMeter.accountNo;
            }
            if ("N/A".equals(model.meterNo)) {
                model.meterNo = activeMeter.meterNo;
            }
            if ("N/A".equals(model.displayName)) {
                model.displayName = activeMeter.label;
            }
        }
        binding.tvName.setText(model.displayName);
        binding.tvAccount.setText("Account: " + model.accountNo);
        binding.tvMeter.setText("Meter: " + model.meterNo);
        binding.tvPhone.setText("Phone: " + model.phone);
        binding.tvAddress.setText("Address: " + model.address);
        binding.tvFeeder.setText("Feeder: " + model.feeder);
        binding.tvPhase.setText("Phase: " + model.phase);
        if (!hasBalance) {
            renderNoBalance();
            return;
        }
        double balance = model.balance;
        double usedThisMonth = model.monthlyBDT;
        double estimatedFull = calculateEstimatedMonthlyBill(usedThisMonth);
        double needToRecharge = estimatedFull - usedThisMonth - balance;
        double threshold = activeMeter.lowBalanceThreshold;
        binding.tvBalance.setText(String.format(Locale.ENGLISH, "BDT %.2f", balance));
        binding.tvUsage.setText(String.format(Locale.ENGLISH, "BDT %.2f", usedThisMonth));
        binding.tvReading.setText("Last updated: " + model.lastReading);
        binding.tvEstBill.setText(String.format(Locale.ENGLISH, "BDT %.2f", estimatedFull));
        binding.tvStateLabel.setText(DescoService.stateLabel(balance, threshold));
        binding.tvStateLabel.setTextColor(DescoService.stateColor(balance, threshold));
        binding.cardSuggest.setVisibility(View.VISIBLE);
        if (needToRecharge > 0) {
            double suggested = Math.ceil(needToRecharge / 100.0) * 100.0;
            binding.tvSuggestRecharge.setText(String.format(Locale.ENGLISH, "Estimated month cost is BDT %.0f. Current balance is BDT %.2f.\nConsider recharging about BDT %.0f.", estimatedFull, balance, suggested));
        } else {
            binding.tvSuggestRecharge.setText(String.format(Locale.ENGLISH, "Estimated month cost is BDT %.0f. Your current balance of BDT %.2f should be sufficient.", estimatedFull, balance));
        }
        boolean lowBalance = DescoService.showAlert(balance, threshold);
        binding.cardAlert.setVisibility(lowBalance ? View.VISIBLE : View.GONE);
        if (lowBalance) {
            binding.tvAlertBanner.setText(String.format(Locale.ENGLISH, "Low balance. Your alert limit is BDT %.0f", threshold));
        }
    }

    private void renderNoBalance() {
        binding.cardAlert.setVisibility(View.GONE);
        binding.cardSuggest.setVisibility(View.GONE);
        binding.tvBalance.setText("BDT —");
        binding.tvUsage.setText("BDT —");
        binding.tvReading.setText("Last updated: —");
        binding.tvEstBill.setText("BDT —");
        binding.tvStateLabel.setText("Data unavailable");
        binding.tvStateLabel.setTextColor(Color.parseColor("#757575"));
    }

    private void loadMonthlyChart() {
        if (activeMeter == null || activeMeter.accountNo == null) {
            showChartEmpty();
            return;
        }
        DateRanges.MonthRange range = DateRanges.lastTwelveMonths(Calendar.getInstance());
        DescoService.getInstance().fetchMonthly(activeMeter.accountNo, range.from, range.to, new Callback<MonthlyResponse>() {
            @Override public void onResponse(Call<MonthlyResponse> call, Response<MonthlyResponse> response) {
                if (binding == null) {
                    return;
                }
                if (response.isSuccessful() && response.body() != null && response.body().data != null && !response.body().data.isEmpty()) {
                    cachedMonthlyRecords = response.body().data;
                    binding.tvChartEmpty.setVisibility(View.GONE);
                    renderChart(cachedMonthlyRecords);
                } else {
                    showChartEmpty();
                }
            }

            @Override public void onFailure(Call<MonthlyResponse> call, Throwable throwable) {
                if (binding != null) {
                    showChartEmpty();
                }
            }
        });
    }

    private void configureChart() {
        XAxis xAxis = binding.barChart.getXAxis();
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setDrawGridLines(false);
        xAxis.setTextSize(10f);
        xAxis.setLabelRotationAngle(0f);
        xAxis.setTextColor(Color.parseColor("#667085"));
        binding.barChart.getDescription().setEnabled(false);
        binding.barChart.getLegend().setEnabled(false);
        binding.barChart.getAxisRight().setEnabled(false);
        binding.barChart.getAxisLeft().setTextColor(Color.parseColor("#667085"));
        binding.barChart.getAxisLeft().setGridColor(Color.parseColor("#E4E7EC"));
        binding.barChart.setDrawGridBackground(false);
        binding.barChart.setDrawBorders(false);
        binding.barChart.setExtraBottomOffset(10f);
    }

    private void showChartEmpty() {
        if (binding == null) {
            return;
        }
        binding.tvChartEmpty.setVisibility(View.VISIBLE);
        binding.barChart.clear();
        binding.barChart.setNoDataText("");
        binding.barChart.invalidate();
    }

    private void renderChart(List<MonthlyResponse.MonthlyRecord> records) {
        List<BarEntry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        String[] monthNames = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
        for (int i = 0; i < records.size(); i++) {
            MonthlyResponse.MonthlyRecord record = records.get(i);
            entries.add(new BarEntry(i, showBDT ? (float) record.amount : (float) record.consumption));
            labels.add(resolveMonthLabel(record.month, monthNames));
        }
        int barColor = Color.parseColor(showBDT ? "#0F9D58" : "#0B57D0");
        BarDataSet dataSet = new BarDataSet(entries, showBDT ? "BDT" : "kWh");
        dataSet.setColor(barColor);
        dataSet.setValueTextColor(barColor);
        dataSet.setValueTextSize(9f);
        dataSet.setValueFormatter(new ValueFormatter() {
            @Override public String getFormattedValue(float value) {
                if (showBDT) {
                    return String.format(Locale.ENGLISH, "BDT %.0f", value);
                }
                return value == (int) value ? String.valueOf((int) value) : String.format(Locale.ENGLISH, "%.1f", value);
            }
        });
        BarData data = new BarData(dataSet);
        data.setBarWidth(0.55f);
        binding.barChart.setData(data);
        binding.barChart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        binding.barChart.getXAxis().setLabelCount(records.size(), true);
        binding.barChart.animateY(600);
        binding.barChart.invalidate();
    }

    private String resolveMonthLabel(String rawValue, String[] monthNames) {
        String raw = rawValue == null ? "" : rawValue;
        try {
            int month = raw.contains("-") && raw.length() >= 7 ? Integer.parseInt(raw.split("-")[1].trim()) : raw.length() >= 6 ? Integer.parseInt(raw.substring(4, 6)) : -1;
            return month >= 1 && month <= 12 ? monthNames[month - 1] : raw;
        } catch (Exception ignored) {
            return raw;
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
