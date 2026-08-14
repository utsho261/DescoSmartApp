package com.example.descosmartapp.ui.fragments;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.example.descosmartapp.databinding.FragmentSettingsBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.db.MeterProfile;
import com.example.descosmartapp.ui.AddMeterActivity;
import com.example.descosmartapp.ui.adapters.MeterManageAdapter;
import com.example.descosmartapp.worker.WorkScheduler;
import java.util.Collections;
import java.util.List;

public class SettingsFragment extends Fragment {
    private FragmentSettingsBinding binding;
    private AppDatabase db;

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        db = AppDatabase.getInstance(requireContext());
        binding.recyclerMeters.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.btnAddNewMeter.setOnClickListener(view -> startActivity(new Intent(requireContext(), AddMeterActivity.class)));
        binding.btnReschedule.setOnClickListener(view -> resetSchedule());
        return binding.getRoot();
    }

    private void resetSchedule() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(requireContext(), "Notification permission is disabled. Enable it first.", Toast.LENGTH_LONG).show();
            return;
        }
        WorkScheduler.resetSchedule(requireContext());
        Toast.makeText(requireContext(), "Alert schedule reset", Toast.LENGTH_SHORT).show();
    }

    @Override public void onResume() {
        super.onResume();
        loadMeters();
    }

    private void loadMeters() {
        if (binding == null) {
            return;
        }
        DbExecutor.query(() -> db.meterDao().getAllMeters(), result -> {
            if (binding == null) {
                return;
            }
            List<MeterProfile> meters = result == null ? Collections.emptyList() : result;
            Context context = getContext();
            if (context == null) return;
            binding.recyclerMeters.setAdapter(new MeterManageAdapter(meters, context, db, this::loadMeters));
        });
    }

    @Override public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
