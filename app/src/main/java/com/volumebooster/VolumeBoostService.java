package com.volumebooster;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import androidx.core.app.NotificationCompat;

public class VolumeBoostService extends Service {

    private static final String TAG = "VolumeBoostService";
    private static final String CHANNEL_ID = "volume_boost_channel_v2";
    private static final int NOTIFICATION_ID = 1;
    private static final String PREFS = "vb_prefs";
    private static final String KEY_GAIN = "gain";
    private static final String KEY_ENABLED = "enabled";

    /** Broadcast enviado a MainActivity cuando el servicio para. */
    public static final String ACTION_STOPPED = "com.volumebooster.ACTION_STOPPED";

    /** Extra opcional de ACTION_STOPPED con el motivo cuando el servicio para por un error. */
    public static final String EXTRA_ERROR = "error";

    /** true mientras el servicio está en ejecución (mismo proceso que MainActivity). */
    public static volatile boolean isRunning = false;

    private static final long WATCHDOG_INTERVAL_MS = 10_000; // 10 segundos
    // Agrupa las actualizaciones al arrastrar la barra: Android descarta las notificaciones demasiado frecuentes
    private static final long NOTIFICATION_UPDATE_DELAY_MS = 300;

    private LoudnessEnhancer loudnessEnhancer;
    private int currentGain = 500;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable watchdogRunnable = new Runnable() {
        @Override
        public void run() {
            checkAndReapplyBoost();
            handler.postDelayed(this, WATCHDOG_INTERVAL_MS);
        }
    };
    private final Runnable notificationUpdater = this::updateNotification;

    @Override
    public void onCreate() {
        super.onCreate();
        isRunning = true;
        createNotificationChannel();
        loadSavedGain();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // Reinicio por el sistema (intent == null)
        if (intent == null) {
            if (!isEnabledSaved()) {
                stopSelf();
                return START_NOT_STICKY;
            }
            if (!enterForeground()) {
                return START_NOT_STICKY;
            }
            applyBoost(currentGain);
            return START_STICKY;
        }

        String action = intent.getAction();
        if (action == null) action = "START";

        switch (action) {
            case "START":
                currentGain = intent.getIntExtra("gain", 500);
                saveState(currentGain, true);
                if (!enterForeground()) {
                    return START_NOT_STICKY;
                }
                if (applyBoost(currentGain)) {
                    Toast.makeText(this, R.string.amplification_activated, Toast.LENGTH_SHORT).show();
                }
                break;

            case "UPDATE_GAIN":
                currentGain = intent.getIntExtra("gain", currentGain);
                saveState(currentGain, true);
                if (updateGain(currentGain) || applyBoost(currentGain)) {
                    scheduleNotificationUpdate();
                }
                break;

            case "STOP":
                saveEnabled(false);
                releaseBoost();
                removeForegroundNotification();
                notifyStopped(null);
                stopSelf();
                break;

            default:
                Log.w(TAG, "Acción desconocida: " + action);
        }

        return START_STICKY;
    }

    // ─── Foreground ───────────────────────────────────────────────────────────

    /** Llama startForeground. Si falla, para el servicio y devuelve false. */
    private boolean enterForeground() {
        try {
            startForeground(NOTIFICATION_ID, buildNotification(currentGain));
            return true;
        } catch (Exception e) {
            Log.e(TAG, "startForeground falló: ", e);
            saveEnabled(false);
            notifyStopped(getString(R.string.error_starting_service) + " " + e.getMessage());
            stopSelf();
            return false;
        }
    }

    /** Elimina la notificación de forma fiable en todas las versiones de Android. */
    private void removeForegroundNotification() {
        handler.removeCallbacks(notificationUpdater);
        if (Build.VERSION.SDK_INT >= 33) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        // Cancelación explícita por si Android la mantiene en caché (especialmente ongoing=true)
        try {
            getSystemService(NotificationManager.class).cancel(NOTIFICATION_ID);
        } catch (Exception e) {
            Log.w(TAG, "Error cancelando notificación: " + e.getMessage());
        }
    }
    // ─── Boost ────────────────────────────────────────────────────────────────

    /** Crea el enhancer. Si el dispositivo no lo soporta, para el servicio y devuelve false. */
    private boolean applyBoost(int gainMb) {
        releaseBoost();
        if (tryApplyBoost(gainMb, 0) || tryApplyBoost(gainMb, -1)) {
            startWatchdog();
            return true;
        }
        Log.e(TAG, "LoudnessEnhancer no soportado en este dispositivo");
        saveEnabled(false);
        removeForegroundNotification();
        notifyStopped(getString(R.string.error_boost_unsupported));
        stopSelf();
        return false;
    }

    private boolean tryApplyBoost(int gainMb, int sessionId) {
        try {
            loudnessEnhancer = new LoudnessEnhancer(sessionId);
            loudnessEnhancer.setTargetGain(gainMb);
            loudnessEnhancer.setEnabled(true);
            Log.d(TAG, "Boost aplicado (sesión " + sessionId + "): +" + (gainMb / 100.0) + " dB");
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Sesión " + sessionId + " falló: " + e.getMessage());
            releaseEnhancer();
            return false;
        }
    }

    /** Cambia la ganancia del enhancer activo sin recrearlo. Devuelve false si hay que recrearlo. */
    private boolean updateGain(int gainMb) {
        if (loudnessEnhancer == null) {
            return false;
        }
        try {
            loudnessEnhancer.setTargetGain(gainMb);
            return true;
        } catch (Exception e) {
            Log.w(TAG, "setTargetGain falló, se recrea el enhancer: " + e.getMessage());
            return false;
        }
    }

    private void releaseBoost() {
        stopWatchdog();
        releaseEnhancer();
    }

    private void releaseEnhancer() {
        LoudnessEnhancer enhancer = loudnessEnhancer;
        loudnessEnhancer = null;
        if (enhancer == null) {
            return;
        }
        try {
            enhancer.setEnabled(false);
        } catch (Exception e) {
            Log.w(TAG, "Error desactivando enhancer: " + e.getMessage());
        }
        try {
            enhancer.release();
        } catch (Exception e) {
            Log.e(TAG, "Error liberando enhancer: ", e);
        }
    }

    // ─── Watchdog ─────────────────────────────────────────────────────────────

    private void startWatchdog() {
        handler.removeCallbacks(watchdogRunnable);
        handler.postDelayed(watchdogRunnable, WATCHDOG_INTERVAL_MS);
    }

    private void stopWatchdog() {
        handler.removeCallbacks(watchdogRunnable);
    }

    /**
     * Comprueba si el LoudnessEnhancer sigue activo.
     * Si Android lo ha invalidado (sin audio activo), lo re-crea.
     */
    private void checkAndReapplyBoost() {
        boolean active;
        try {
            active = loudnessEnhancer != null && loudnessEnhancer.getEnabled();
        } catch (Exception e) {
            Log.w(TAG, "Watchdog: error al verificar enhancer: " + e.getMessage());
            active = false;
        }
        if (active) {
            return;
        }
        Log.d(TAG, "Watchdog: enhancer inactivo, re-aplicando...");
        // No llamar a applyBoost(): pararía el servicio ante un fallo que puede ser transitorio
        releaseEnhancer();
        if (!tryApplyBoost(currentGain, 0) && !tryApplyBoost(currentGain, -1)) {
            Log.e(TAG, "Watchdog: no se pudo re-aplicar el boost");
        }
    }

    // ─── Notificación ─────────────────────────────────────────────────────────

    private void scheduleNotificationUpdate() {
        handler.removeCallbacks(notificationUpdater);
        handler.postDelayed(notificationUpdater, NOTIFICATION_UPDATE_DELAY_MS);
    }

    private void updateNotification() {
        try {
            getSystemService(NotificationManager.class)
                    .notify(NOTIFICATION_ID, buildNotification(currentGain));
        } catch (Exception e) {
            Log.e(TAG, "Error actualizando notificación: ", e);
        }
    }

    private Notification buildNotification(int gainMb) {
        Intent openIntent = new Intent(this, MainActivity.class);
        // Reutiliza la MainActivity ya abierta en vez de apilar otra instancia
        openIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPending = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, VolumeBoostService.class);
        stopIntent.setAction("STOP");
        PendingIntent stopPending = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        double db = gainMb / 100.0;
        String text = String.format(getString(R.string.notification_amplification_format), db);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.service_title_active))
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(openPending)
                .addAction(0, getString(R.string.notification_action_stop), stopPending)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build();
    }

    // ─── Estado / prefs ───────────────────────────────────────────────────────

    private void loadSavedGain() {
        currentGain = getSharedPreferences(PREFS, MODE_PRIVATE).getInt(KEY_GAIN, 500);
    }

    private boolean isEnabledSaved() {
        return getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_ENABLED, false);
    }

    private void saveState(int gain, boolean enabled) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt(KEY_GAIN, gain)
                .putBoolean(KEY_ENABLED, enabled)
                .apply();
    }

    private void saveEnabled(boolean enabled) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply();
    }

    private void notifyStopped(String error) {
        // setPackage: el receptor de MainActivity no es exportado y solo admite broadcasts explícitos
        Intent intent = new Intent(ACTION_STOPPED).setPackage(getPackageName());
        if (error != null) {
            intent.putExtra(EXTRA_ERROR, error);
        }
        sendBroadcast(intent);
    }

    // ─── Canal ────────────────────────────────────────────────────────────────

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.service_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription(getString(R.string.service_channel_description));
            channel.setSound(null, null);
            channel.enableVibration(false);
            getSystemService(NotificationManager.class).createNotificationChannel(channel);
        }
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        isRunning = false;
        handler.removeCallbacks(notificationUpdater);
        releaseBoost();
        super.onDestroy();
    }
}
