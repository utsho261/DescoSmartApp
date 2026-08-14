package com.example.descosmartapp.ui.fragments;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.example.descosmartapp.databinding.FragmentReportsBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.service.DescoService;
import com.example.descosmartapp.utils.ReportPdfGenerator;

public class ReportsFragment extends Fragment {
    private FragmentReportsBinding binding;
    private boolean generatingReport;
    private final ActivityResultLauncher<String> storagePermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
        if (granted) {
            generateReport();
        } else if (isAdded()) {
            Toast.makeText(requireContext(), "Storage permission is required to save PDF reports.", Toast.LENGTH_LONG).show();
        }
    });

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentReportsBinding.inflate(inflater, container, false);
        binding.btnGenerate.setOnClickListener(view -> startGenerate());
        return binding.getRoot();
    }

    private void startGenerate() {
        if (generatingReport) {
            return;
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        generateReport();
    }

    private void generateReport() {
        if (binding == null) {
            return;
        }
        Context context = getContext();
        if (context == null) return;
        setGenerating(true, "Finding active meter...");
        Context appContext = context.getApplicationContext();
        DbExecutor.query(() -> AppDatabase.getInstance(appContext).meterDao().getActiveMeter(), meter -> {
            if (binding == null || !isAdded()) {
                return;
            }
            if (meter == null) {
                finishWithError("No active meter found.");
            } else {
                fetchReportData(appContext, meter);
            }
        }, error -> finishWithError("Could not read the active meter."));
    }

    private void fetchReportData(Context appContext, MeterProfile meter) {
        binding.tvReportStatus.setText("Collecting balance and recharge data...");
        ReportState state = new ReportState();
        Runnable finish = () -> {
            if (!state.completed()) {
                return;
            }
            if (binding == null || !isAdded()) {
                return;
            }
            if (state.recharges == null || !state.recharges.hasAnyResponse()) {
                finishWithError("Recharge data could not be loaded from DESCO.");
                return;
            }
            if (state.recharges.records == null || state.recharges.records.isEmpty()) {
                Context toastCtx = getContext();
                if (toastCtx != null) Toast.makeText(toastCtx, "No recharge history found, but generating report with current balance.", Toast.LENGTH_LONG).show();
            }
            generatePdf(appContext, meter, state.customerBalance, state.recharges);
        };
        DescoService.getInstance().fetchCustomerAndBalance(meter.accountNo, result -> {
            state.customerBalance = result;
            finish.run();
        });
        DescoService.getInstance().fetchRechargeYear(meter.accountNo, result -> {
            state.recharges = result;
            finish.run();
        });
    }

    private void generatePdf(Context appContext, MeterProfile meter, DescoService.CustomerBalanceResult customerBalance, DescoService.RechargeYearResult recharges) {
        if (binding != null) {
            binding.tvReportStatus.setText("Generating PDF report...");
        }
        DbExecutor.query(() -> ReportPdfGenerator.generateRechargeReport(appContext, meter, customerBalance == null ? null : customerBalance.customer, customerBalance == null ? null : customerBalance.balance, recharges.records, recharges.dateFrom, recharges.dateTo), savedPath -> {
            if (binding == null) {
                return;
            }
            setGenerating(false, savedPath == null ? "PDF report generation failed." : "PDF report saved successfully:\n" + savedPath);
            Context toastCtx = getContext();
            if (toastCtx != null) Toast.makeText(toastCtx, savedPath == null ? "Could not save the PDF report." : "PDF saved in Downloads/DescoReports", Toast.LENGTH_LONG).show();
        }, error -> finishWithError("PDF report generation failed."));
    }

    private void setGenerating(boolean generating, String status) {
        generatingReport = generating;
        if (binding == null) {
            return;
        }
        binding.progressReport.setVisibility(generating ? View.VISIBLE : View.GONE);
        binding.btnGenerate.setEnabled(!generating);
        binding.tvReportStatus.setText(status);
    }

    private void finishWithError(String message) {
        if (binding == null) {
            return;
        }
        setGenerating(false, message);
        Context toastCtx = getContext();
        if (toastCtx != null) Toast.makeText(toastCtx, message, Toast.LENGTH_LONG).show();
    }

    private static final class ReportState {
        private int finished;
        DescoService.CustomerBalanceResult customerBalance;
        DescoService.RechargeYearResult recharges;
        synchronized boolean completed() {
            return ++finished == 2;
        }
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        generatingReport = false;
        binding = null;
    }
}
