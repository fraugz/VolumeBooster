package com.volumebooster;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

import androidx.core.app.NotificationCompat;

public class VolumeBoostService extends Service {

    private static final String TAG = "VolumeBoostService";
    private static final String CHANNEL_ID = "volume_boost_channel";
    private static final int NOTIFICATION_ID = 1;

    private LoudnessEnhancer loudnessEnhancer;
    private int currentGain = 500;
    private String lastError = null;

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            createNotificationChannel();
        } catch (Exception e) {
            Log.e(TAG, "Error en onCreate: ", e);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) {
            // El servicio fue reiniciado por el sistema tras ser matado
            // Intentar arrancar en foreground con la última configuración
            try {
                startForeground(NOTIFICATION_ID, buildNotification(currentGain, null));
                applyBoost(currentGain);
            } catch (Exception e) {
                Log.e(TAG, "Error al reiniciar servicio: ", e);
            }
            return START_STICKY;
        }

        String action = intent.getAction();
        if (action == null) action = "START";

        try {
            switch (action) {
                case "START":
                    currentGain = intent.getIntExtra("gain", 500);
                    startForeground(NOTIFICATION_ID, buildNotification(currentGain, null));
                    applyBoost(currentGain);
                    break;

                case "UPDATE_GAIN":
                    currentGain = intent.getIntExtra("gain", currentGain);
                    applyBoost(currentGain);
                    updateNotification();
                    break;

                case "STOP":
                    releaseBoost();
                    stopForeground(true);
                    stopSelf();
                    break;

                default:
                    Log.w(TAG, getString(R.string.unknown_action) + " " + action);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error en onStartCommand (" + action + "): ", e);
            lastError = e.getMessage();
            // Actualizar notificación con el error para que sea visible
            try {
                updateNotification();
            } catch (Exception ignored) {}
        }

        return START_STICKY;
    }

    private void applyBoost(int gainMb) {
        try {
            releaseBoost();
            loudnessEnhancer = new LoudnessEnhancer(0); // sesión global
            loudnessEnhancer.setTargetGain(gainMb);
            loudnessEnhancer.setEnabled(true);
            lastError = null;
            Log.d(TAG, "Boost aplicado: +" + (gainMb / 100.0) + " dB");
        } catch (Exception e) {
            lastError = e.getMessage();
            Log.e(TAG, "Error aplicando boost (sesión 0): ", e);

            // Fallback: intentar con sesión -1 (algunos dispositivos)
            try {
                loudnessEnhancer = new LoudnessEnhancer(-1);
                loudnessEnhancer.setTargetGain(gainMb);
                loudnessEnhancer.setEnabled(true);
                lastError = null;
                Log.d(TAG, "Boost aplicado con sesión -1");
            } catch (Exception e2) {
                lastError = "LoudnessEnhancer no soportado: " + e2.getMessage();
                Log.e(TAG, "Fallback también falló: ", e2);
                // Enviar broadcast para informar a la UI
                Intent errIntent = new Intent("com.volumebooster.BOOST_ERROR");
                errIntent.putExtra("error", lastError);
                sendBroadcast(errIntent);
            }
        }
    }

    private void releaseBoost() {
        if (loudnessEnhancer != null) {
            try {
                loudnessEnhancer.setEnabled(false);
                loudnessEnhancer.release();
            } catch (Exception e) {
                Log.e(TAG, "Error liberando enhancer: ", e);
            }
            loudnessEnhancer = null;
        }
    }

    private void updateNotification() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            nm.notify(NOTIFICATION_ID, buildNotification(currentGain, lastError));
        } catch (Exception e) {
            Log.e(TAG, "Error actualizando notificación: ", e);
        }
    }

    private Notification buildNotification(int gainMb, String error) {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        double db = gainMb / 100.0;
        String title = error != null ? getString(R.string.service_title_error) : getString(R.string.service_title_active);
        String text  = error != null
                ? getString(R.string.inline_error_prefix) + error
                : String.format(getString(R.string.notification_amplification_format), db);

        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle(title)
                .setContentText(text)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentIntent(pendingIntent)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.service_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription(getString(R.string.service_channel_description));
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(channel);
        }
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        releaseBoost();
        super.onDestroy();
    }
}
