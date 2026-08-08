package com.example.descosmartapp.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.descosmartapp.databinding.ActivityLoginBinding;
import com.example.descosmartapp.service.MeterRegistration;
import com.example.descosmartapp.utils.UiInsets;
import com.example.descosmartapp.worker.WorkScheduler;

public class LoginActivity extends AppCompatActivity {
    private ActivityLoginBinding binding;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        UiInsets.applySystemBars(this);
        binding.btnVerify.setOnClickListener(view -> {
            String input = binding.etInput.getText().toString().trim();
            String label = binding.etLabel.getText().toString().trim();
            if (input.isEmpty()) {
                Toast.makeText(this, "Enter an account or meter number", Toast.LENGTH_SHORT).show();
                return;
            }
            verifyAndSave(input, label.isEmpty() ? "My Meter" : label);
        });
    }

    private void verifyAndSave(String input, String label) {
        setLoading(true);
        MeterRegistration.register(this, input, label, MeterRegistration.Mode.FIRST_METER, (status, meterId) -> {
            if (isFinishing()) {
                return;
            }
            setLoading(false);
            switch (status) {
                case SAVED:
                case EXISTING_ACTIVATED:
                    WorkScheduler.scheduleAll(this);
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                    break;
                case NOT_FOUND:
                    Toast.makeText(this, "Meter not found. Check the number and try again.", Toast.LENGTH_LONG).show();
                    break;
                case NETWORK_ERROR:
                    Toast.makeText(this, "Network error. Please try again.", Toast.LENGTH_LONG).show();
                    break;
                default:
                    Toast.makeText(this, "Could not save the meter.", Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        binding.progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.btnVerify.setEnabled(!loading);
    }
}
