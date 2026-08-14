package com.example.descosmartapp.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.descosmartapp.databinding.ActivityAddMeterBinding;
import com.example.descosmartapp.db.AppDatabase;
import com.example.descosmartapp.db.DbExecutor;
import com.example.descosmartapp.service.MeterRegistration;
import com.example.descosmartapp.utils.UiInsets;
import com.example.descosmartapp.worker.WorkScheduler;

public class AddMeterActivity extends AppCompatActivity {
    private ActivityAddMeterBinding binding;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAddMeterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        UiInsets.applySystemBars(this);
        binding.btnAdd.setOnClickListener(view -> prepareMeter());
    }

    private void prepareMeter() {
        String input = binding.etInput.getText().toString().trim();
        String label = binding.etLabel.getText().toString().trim();
        if (input.isEmpty()) {
            Toast.makeText(this, "Enter an account or meter number", Toast.LENGTH_SHORT).show();
            return;
        }
        binding.btnAdd.setEnabled(false);
        if (!label.isEmpty()) {
            addMeter(input, label);
            return;
        }
        DbExecutor.query(() -> AppDatabase.getInstance(this).meterDao().getCount(), count -> {
            if (isFinishing()) return;
            addMeter(input, "Meter " + ((count == null ? 0 : count) + 1));
        }, error -> {
            if (isFinishing()) return;
            binding.btnAdd.setEnabled(true);
            Toast.makeText(this, "Could not read saved meters.", Toast.LENGTH_LONG).show();
        });
    }

    private void addMeter(String input, String label) {
        setLoading(true);
        MeterRegistration.register(this, input, label, MeterRegistration.Mode.ADDITIONAL_METER, (status, meterId) -> {
            if (isFinishing()) {
                return;
            }
            setLoading(false);
            switch (status) {
                case SAVED:
                    WorkScheduler.scheduleAll(this);
                    Toast.makeText(this, label + " added successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                    break;
                case DUPLICATE:
                    Toast.makeText(this, "This meter has already been added.", Toast.LENGTH_LONG).show();
                    break;
                case NOT_FOUND:
                    Toast.makeText(this, "Meter not found.", Toast.LENGTH_LONG).show();
                    break;
                case NETWORK_ERROR:
                    Toast.makeText(this, "Connection failed.", Toast.LENGTH_LONG).show();
                    break;
                default:
                    Toast.makeText(this, "Could not save the meter.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progressAdd.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnAdd.setEnabled(!loading);
    }
}
