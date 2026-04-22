package com.volumebooster;

import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final String PREFS = "vb_prefs";
    private static final String KEY_GAIN = "gain";
    private static final String KEY_ENABLED = "enabled";

    private SeekBar seekBarBoost;
    private SeekBar seekBarSystem;
    private TextView tvGainValue;
    private TextView tvStatus;
    private TextView tvErrorInfo;
    private TextView tvSystemVolume;
    private ToggleButton toggleButton;
    private ImageView speakerIcon;
    private Button btnReset;

    private AudioManager audioManager;
    private int currentGain = 500;
    private boolean isEnabled = false;
    private int maxSystemVolume;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable volumeUpdater = new Runnable() {
        @Override
        public void run() {
            updateSystemVolumeBar();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            Log.e(TAG, "Crash uncontrolled: ", throwable);
            runOnUiThread(() -> showErrorDialog(getString(R.string.error_unexpected), throwable));
        });

        try {
            setContentView(R.layout.activity_main);
            initViews();
            initAudioManager();
            loadPreferences();
            setupBoostSeekBar();
            setupSystemSeekBar();
            setupToggleButton();
            setupResetButton();

            if (isEnabled) {
                startBoostService();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error in onCreate: ", e);
            showErrorDialog(getString(R.string.error_starting_app), e);
        }
    }

    private void initViews() {
        seekBarBoost   = findViewById(R.id.seekBarBoost);
        seekBarSystem  = findViewById(R.id.seekBarSystem);
        tvGainValue    = findViewById(R.id.tvGainValue);
        tvStatus       = findViewById(R.id.tvStatus);
        tvErrorInfo    = findViewById(R.id.tvErrorInfo);
        tvSystemVolume = findViewById(R.id.tvSystemVolume);
        toggleButton   = findViewById(R.id.toggleButton);
        speakerIcon    = findViewById(R.id.speakerIcon);
        btnReset       = findViewById(R.id.btnReset);
    }

    private void initAudioManager() {
        audioManager    = (AudioManager) getSystemService(AUDIO_SERVICE);
        maxSystemVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
    }

    private void loadPreferences() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        currentGain = prefs.getInt(KEY_GAIN, 500);
        isEnabled   = prefs.getBoolean(KEY_ENABLED, false);
    }

    private void setupBoostSeekBar() {
        seekBarBoost.setMax(2000);
        seekBarBoost.setProgress(currentGain);
        updateGainLabel(currentGain);

        seekBarBoost.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                currentGain = progress;
                updateGainLabel(progress);
                if (isEnabled) sendGainToService(progress);
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit().putInt(KEY_GAIN, currentGain).apply();
            }
        });
    }

    private void setupSystemSeekBar() {
        seekBarSystem.setMax(maxSystemVolume);
        updateSystemVolumeBar();

        seekBarSystem.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    try {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                        updateSystemVolumeLabel(progress);
                    } catch (Exception e) {
                        Log.e(TAG, "Error adjusting system volume: ", e);
                        showInlineError(getString(R.string.error_changing_volume) + " " + e.getMessage());
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
    }

    private void setupToggleButton() {
        toggleButton.setChecked(isEnabled);
        updateUI(isEnabled);

        toggleButton.setOnCheckedChangeListener((btn, checked) -> {
            try {
                isEnabled = checked;
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit().putBoolean(KEY_ENABLED, isEnabled).apply();
                if (isEnabled) {
                    startBoostService();
                } else {
                    stopBoostService();
                }
                updateUI(isEnabled);
                clearInlineError();
            } catch (Exception e) {
                Log.e(TAG, "Error in toggle: ", e);
                showInlineError(getString(R.string.error_changing_state) + " " + e.getMessage());
                isEnabled = !checked;
                toggleButton.setChecked(isEnabled);
            }
        });
    }

    private void setupResetButton() {
        btnReset.setOnClickListener(v -> {
            try {
                if (isEnabled) {
                    isEnabled = false;
                    toggleButton.setChecked(false);
                    stopBoostService();
                }
                currentGain = 0;
                seekBarBoost.setProgress(0);
                updateGainLabel(0);
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit().putInt(KEY_GAIN, 0).putBoolean(KEY_ENABLED, false).apply();

                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxSystemVolume, 0);
                updateSystemVolumeBar();
                updateUI(false);
                clearInlineError();
                Toast.makeText(this, getString(R.string.volume_reset), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Log.e(TAG, "Error in reset: ", e);
                showInlineError(getString(R.string.error_reset) + " " + e.getMessage());
            }
        });
    }

    private void updateSystemVolumeBar() {
        try {
            int vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            seekBarSystem.setProgress(vol);
            updateSystemVolumeLabel(vol);
        } catch (Exception e) {
            Log.w(TAG, "Error reading system volume: " + e.getMessage());
        }
    }

    private void updateSystemVolumeLabel(int vol) {
        int percent = maxSystemVolume > 0 ? (vol * 100 / maxSystemVolume) : 0;
        tvSystemVolume.setText(percent + "%");
    }

    private void updateGainLabel(int progress) {
        double db = progress / 100.0;
        tvGainValue.setText(String.format(getString(R.string.gain_format), db));
    }

    private void updateUI(boolean enabled) {
        if (enabled) {
            tvStatus.setText(getString(R.string.amplification_active));
            tvStatus.setTextColor(getColor(R.color.green_active));
            speakerIcon.setImageResource(R.drawable.ic_speaker_high);
        } else {
            tvStatus.setText(getString(R.string.amplification_inactive));
            tvStatus.setTextColor(getColor(R.color.gray_inactive));
            speakerIcon.setImageResource(R.drawable.ic_speaker_low);
        }
    }

    private void showInlineError(String msg) {
        tvErrorInfo.setText(getString(R.string.inline_error_prefix) + msg);
        tvErrorInfo.setVisibility(View.VISIBLE);
    }

    private void clearInlineError() {
        tvErrorInfo.setText("");
        tvErrorInfo.setVisibility(View.GONE);
    }

    private void showErrorDialog(String title, Throwable e) {
        try {
            String msg = e.getClass().getSimpleName() + ": " + e.getMessage();
            if (e.getCause() != null) msg += "\nCausa: " + e.getCause().getMessage();

            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.error_dialog_prefix) + title)
                    .setMessage(msg)
                    .setPositiveButton(getString(R.string.button_close), null)
                    .setNeutralButton(getString(R.string.button_deactivate_boost), (d, w) -> {
                        try { stopBoostService(); } catch (Exception ignored) {}
                        isEnabled = false;
                        updateUI(false);
                    })
                    .show();
        } catch (Exception ignored) {
            Log.e(TAG, "Error showing dialog");
        }
    }

    private void startBoostService() {
        try {
            Intent intent = new Intent(this, VolumeBoostService.class);
            intent.putExtra("gain", currentGain);
            intent.setAction("START");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            Toast.makeText(this, getString(R.string.amplification_activated), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error starting service: ", e);
            showInlineError(getString(R.string.error_starting_service) + " " + e.getMessage());
            isEnabled = false;
            toggleButton.setChecked(false);
        }
    }

    private void stopBoostService() {
        try {
            Intent intent = new Intent(this, VolumeBoostService.class);
            intent.setAction("STOP");
            startService(intent);
            Toast.makeText(this, getString(R.string.amplification_deactivated), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e(TAG, "Error stopping service: ", e);
            showInlineError(getString(R.string.error_stopping_service) + " " + e.getMessage());
        }
    }

    private void sendGainToService(int gain) {
        try {
            Intent intent = new Intent(this, VolumeBoostService.class);
            intent.putExtra("gain", gain);
            intent.setAction("UPDATE_GAIN");
            startService(intent);
        } catch (Exception e) {
            Log.e(TAG, "Error sending gain: ", e);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(volumeUpdater);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(volumeUpdater);
    }
}
