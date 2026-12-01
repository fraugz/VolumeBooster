package com.volumebooster;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.ToggleButton;
import android.widget.ImageView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "MainActivity";
    private static final String PREFS = "vb_prefs";
    private static final String KEY_GAIN = "gain";
    private static final String KEY_ENABLED = "enabled";
    private static final int REQUEST_POST_NOTIFICATIONS = 1001;

    private SeekBar seekBarBoost;
    private SeekBar seekBarSystem;
    private TextView tvGainValue;
    private TextView tvStatus;
    private TextView tvErrorInfo;
    private TextView tvSystemVolume;
    private ToggleButton toggleButton;
    private ImageView speakerIcon;

    private AudioManager audioManager;
    private int currentGain = 500;
    private boolean isEnabled = false;
    private boolean suppressToggleCallback = false;
    private boolean isProcessing = false;
    // true si el texto de error visible es solo el aviso de "sube el volumen", que se gestiona solo
    private boolean volumeHintShown = false;
    private int maxSystemVolume;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable volumeUpdater = new Runnable() {
        @Override
        public void run() {
            updateSystemVolumeBar();
            handler.postDelayed(this, 500);
        }
    };
    private final Runnable enableButtonRunnable = () -> {
        isProcessing = false;
        toggleButton.setEnabled(true);
        toggleButton.setAlpha(1.0f);
        refreshBoostAvailability(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
    };

    /** Recibe el broadcast cuando el servicio para desde la notificación o por error. */
    private final BroadcastReceiver stoppedReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            isEnabled = false;
            resetToggle(false);
            updateUI(false);
            refreshBoostAvailability(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
            String error = intent.getStringExtra(VolumeBoostService.EXTRA_ERROR);
            if (error != null) {
                showInlineError(error);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            setContentView(R.layout.activity_main);
            initViews();
            initAudioManager();
            requestNotificationPermissionIfNeeded();
            loadPreferences();
            setupBoostSeekBar();
            setupSystemSeekBar();
            setupToggleButton();
            updateSystemVolumeBar();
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

    private void setupSystemSeekBar() {
        seekBarSystem.setMax(maxSystemVolume);
        seekBarSystem.setProgress(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
        seekBarSystem.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    try {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0);
                        int percent = maxSystemVolume > 0 ? (progress * 100 / maxSystemVolume) : 0;
                        tvSystemVolume.setText(percent + "%");
                        refreshBoostAvailability(progress);
                    } catch (Exception e) {
                        Log.e(TAG, "Error adjusting volume: ", e);
                    }
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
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

    private void setupToggleButton() {
        toggleButton.setChecked(isEnabled);
        updateUI(isEnabled);

        toggleButton.setOnCheckedChangeListener((btn, checked) -> {
            if (suppressToggleCallback) {
                return;
            }

            if (checked && !isSystemVolumeAtMax()) {
                suppressToggleCallback = true;
                toggleButton.setChecked(false);
                suppressToggleCallback = false;
                showVolumeHint();
                Toast.makeText(this, getString(R.string.system_volume_required_for_boost), Toast.LENGTH_SHORT).show();
                return;
            }

            // Deshabilitar botón mientras procesa
            isProcessing = true;
            toggleButton.setEnabled(false);
            toggleButton.setAlpha(0.4f);
            handler.removeCallbacks(enableButtonRunnable);
            handler.postDelayed(enableButtonRunnable, 2000);

            try {
                if (checked) {
                    if (!startBoostService()) {
                        resetToggle(false);
                        return;
                    }
                } else {
                    stopBoostService();
                }
                isEnabled = checked;
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit().putBoolean(KEY_ENABLED, isEnabled).apply();
                updateUI(isEnabled);
                clearInlineError();
            } catch (Exception e) {
                Log.e(TAG, "Error in toggle: ", e);
                showInlineError(getString(R.string.error_changing_state) + " " + e.getMessage());
                isEnabled = !checked;
                resetToggle(isEnabled);
                refreshBoostAvailability(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC));
            }
        });
    }

    /** Devuelve el botón a un estado estable sin disparar su listener. */
    private void resetToggle(boolean checked) {
        isProcessing = false;
        handler.removeCallbacks(enableButtonRunnable);
        toggleButton.setEnabled(true);
        toggleButton.setAlpha(1.0f);
        suppressToggleCallback = true;
        toggleButton.setChecked(checked);
        suppressToggleCallback = false;
    }

    private void updateSystemVolumeBar() {
        try {
            int vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            seekBarSystem.setMax(maxSystemVolume);
            seekBarSystem.setProgress(vol);
            int percent = maxSystemVolume > 0 ? (vol * 100 / maxSystemVolume) : 0;
            tvSystemVolume.setText(percent + "%");
            refreshBoostAvailability(vol);
        } catch (Exception e) {
            Log.w(TAG, "Error reading system volume: " + e.getMessage());
        }
    }

    private boolean isSystemVolumeAtMax() {
        int vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
        return maxSystemVolume > 0 && vol >= maxSystemVolume;
    }

    private void refreshBoostAvailability(int currentSystemVolume) {
        boolean canBoost = maxSystemVolume > 0 && currentSystemVolume >= maxSystemVolume;
        // La barra de amplificación solo se puede mover con el servicio activo
        seekBarBoost.setEnabled(isEnabled);
        if (!isProcessing) {
            toggleButton.setEnabled(canBoost || isEnabled);
        }

        if (!canBoost && !isEnabled) {
            // No pisar un error real (p. ej. fallo del servicio) con el aviso de volumen
            if (volumeHintShown || tvErrorInfo.getVisibility() != View.VISIBLE) {
                showVolumeHint();
            }
        } else if (volumeHintShown) {
            clearInlineError();
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return;
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }

        ActivityCompat.requestPermissions(
                this,
                new String[]{Manifest.permission.POST_NOTIFICATIONS},
                REQUEST_POST_NOTIFICATIONS
        );
    }

    private void updateSystemVolumeLabel(int vol) {
        int percent = maxSystemVolume > 0 ? (vol * 100 / maxSystemVolume) : 0;
        tvSystemVolume.setText(getString(R.string.system_volume_format, percent + "%"));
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
        volumeHintShown = false;
        tvErrorInfo.setText(getString(R.string.inline_error_prefix) + msg);
        tvErrorInfo.setVisibility(View.VISIBLE);
    }

    private void showVolumeHint() {
        showInlineError(getString(R.string.system_volume_required_for_boost));
        volumeHintShown = true;
    }

    private void clearInlineError() {
        volumeHintShown = false;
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

    /**
     * Pide al servicio que arranque. Devuelve false, dejando el error visible, si no se pudo lanzar.
     * El servicio confirma la activación con su propio toast o avisa del fallo con ACTION_STOPPED.
     */
    private boolean startBoostService() {
        try {
            Intent intent = new Intent(this, VolumeBoostService.class);
            intent.putExtra("gain", currentGain);
            intent.setAction("START");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
            return true;
        } catch (Exception e) {
            Log.e(TAG, "Error starting service: ", e);
            getSharedPreferences(PREFS, MODE_PRIVATE)
                    .edit().putBoolean(KEY_ENABLED, false).apply();
            showInlineError(getString(R.string.error_starting_service) + " " + e.getMessage());
            return false;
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

        boolean savedEnabled = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getBoolean(KEY_ENABLED, false);

        if (savedEnabled && !VolumeBoostService.isRunning) {
            // Prefs dicen activo pero el servicio no está corriendo: reiniciarlo
            isEnabled = startBoostService();
        } else if (!savedEnabled && isEnabled) {
            // El servicio fue parado externamente mientras la Activity estaba en background
            isEnabled = false;
            isProcessing = false;
            handler.removeCallbacks(enableButtonRunnable);
            toggleButton.setEnabled(true);
            toggleButton.setAlpha(1.0f);
            clearInlineError();
        } else {
            isEnabled = savedEnabled;
        }

        suppressToggleCallback = true;
        toggleButton.setChecked(isEnabled);
        suppressToggleCallback = false;
        updateUI(isEnabled);

        IntentFilter filter = new IntentFilter(VolumeBoostService.ACTION_STOPPED);
        ContextCompat.registerReceiver(this, stoppedReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        handler.post(volumeUpdater);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(volumeUpdater);
        try { unregisterReceiver(stoppedReceiver); } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
