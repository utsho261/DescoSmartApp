package com.example.descosmartapp.ui;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.example.descosmartapp.R;
import com.example.descosmartapp.databinding.ActivityMainBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.service.DescoService;
import com.example.descosmartapp.ui.fragments.DashboardFragment;
import com.example.descosmartapp.ui.fragments.HistoryFragment;
import com.example.descosmartapp.ui.fragments.ReportsFragment;
import com.example.descosmartapp.ui.fragments.SettingsFragment;
import com.example.descosmartapp.utils.UiInsets;
import com.example.descosmartapp.worker.WorkScheduler;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private AppDatabase db;

    @Override protected void onCreate(Bundle savedInstanceState) {
        // DESIGN PATTERN: TEMPLATE METHOD (Master Plan)
        // Why: The Android system has a master plan for starting a screen. We just plug our own code into its empty spots.
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        UiInsets.applySystemBars(this);
        db = AppDatabase.getInstance(this);
        requestNotificationPermission();
        DescoService.initNotificationChannel(this);
        WorkScheduler.resetSchedule(this);
        binding.btnSwitchMeter.setOnClickListener(view -> showMeterSwitchDialog());
        binding.bottomNav.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();
            if (id == R.id.nav_dashboard) {
                fragment = new DashboardFragment();
            } else if (id == R.id.nav_history) {
                fragment = new HistoryFragment();
            } else if (id == R.id.nav_reports) {
                fragment = new ReportsFragment();
            } else if (id == R.id.nav_settings) {
                fragment = new SettingsFragment();
            } else {
                return false;
            }
            showFragment(fragment);
            return true;
        });
        if (savedInstanceState == null) {
            binding.bottomNav.getMenu().findItem(R.id.nav_dashboard).setChecked(true);
            showFragment(new DashboardFragment());
        }
    }

    private void showFragment(Fragment fragment) {
        getSupportFragmentManager().beginTransaction().replace(R.id.fragmentContainer, fragment).commit();
    }

    public void updateMeterHeader() {
        DbExecutor.query(() -> db.meterDao().getActiveMeter(), active -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            binding.tvActiveMeter.setText(active == null ? "No active meter" : active.label + "  (" + active.accountNo + ")");
        });
    }

    private void showMeterSwitchDialog() {
        DbExecutor.query(() -> db.meterDao().getAllMeters(), result -> {
            if (isFinishing()) {
                return;
            }
            List<MeterProfile> meters = result == null ? Collections.emptyList() : result;
            String[] labels = new String[meters.size() + 1];
            for (int i = 0; i < meters.size(); i++) {
                labels[i] = meters.get(i).label + " — " + meters.get(i).accountNo;
            }
            labels[meters.size()] = "+ Add new meter";
            new AlertDialog.Builder(this).setTitle("Switch meter").setItems(labels, (dialog, which) -> {
                if (which == meters.size()) {
                    startActivity(new Intent(this, AddMeterActivity.class));
                    return;
                }
                MeterProfile selected = meters.get(which);
                DbExecutor.query(() -> {
                    db.meterDao().activateMeter(selected.id);
                    return true;
                }, ignored -> {
                    if (isFinishing() || isDestroyed()) return;
                    updateMeterHeader();
                    if (binding.bottomNav.getSelectedItemId() == R.id.nav_dashboard) {
                        showFragment(new DashboardFragment());
                    } else {
                        binding.bottomNav.setSelectedItemId(R.id.nav_dashboard);
                    }
                    Toast.makeText(this, selected.label + " selected", Toast.LENGTH_SHORT).show();
                });
            }).show();
        });
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        updateMeterHeader();
    }
}
