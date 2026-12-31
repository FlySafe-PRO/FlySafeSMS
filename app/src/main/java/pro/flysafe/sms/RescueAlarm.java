package pro.flysafe.sms;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import androidx.core.content.ContextCompat;

import pro.flysafe.sms.util.Util;

/** Siren and flashing light that help rescuers find the pilot. Stops after a minute or on unlock. */
final class RescueAlarm {
    static final long DURATION_MS = 60_000;
    private static final int SAMPLE_RATE = 44_100;
    private static final long BLINK_MS = 400;

    // Only used on the main thread, while the service is alive.
    @android.annotation.SuppressLint("StaticFieldLeak")
    private static RescueAlarm active;
    private final Context context;
    private final Runnable onStopped;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::stop;
    private final Runnable blink = this::blink;
    // Whoever unlocks the phone has found it. On a phone already in use, the power button stops the alarm.
    private final BroadcastReceiver found = new BroadcastReceiver() {
        @Override
        public void onReceive(Context ctx, Intent intent) {
            stop();
        }
    };
    private AudioTrack track;
    private int previousVolume = -1;
    private String camera;
    private boolean lit;
    private boolean running;

    RescueAlarm(Context context, Runnable onStopped) {
        this.context = context;
        this.onStopped = onStopped;
    }

    /** Opening the app stops the alarm. */
    static void stopActive() {
        if (active != null) active.stop();
    }

    boolean isRunning() {
        return running;
    }

    void start(boolean siren, boolean light) {
        if (!running) {
            running = true;
            active = this;
            IntentFilter filter = new IntentFilter(Intent.ACTION_USER_PRESENT);
            KeyguardManager keyguard = context.getSystemService(KeyguardManager.class);
            PowerManager power = context.getSystemService(PowerManager.class);
            // A locked screen that lights up for the SMS and times out again must not stop the alarm.
            if (keyguard != null && !keyguard.isKeyguardLocked() && power != null && power.isInteractive()) {
                filter.addAction(Intent.ACTION_SCREEN_OFF);
            }
            ContextCompat.registerReceiver(context, found, filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED);
        }
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, DURATION_MS);
        if (siren && track == null) startSiren();
        if (light && camera == null) startLight();
    }

    void stop() {
        if (!running) return;
        running = false;
        if (active == this) active = null;
        handler.removeCallbacks(timeout);
        handler.removeCallbacks(blink);
        context.unregisterReceiver(found);
        if (track != null) {
            track.release();
            track = null;
            if (previousVolume >= 0) setAlarmVolume(previousVolume);
        }
        if (camera != null) {
            setTorch(false);
            camera = null;
        }
        onStopped.run();
    }

    private void startSiren() {
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio != null) {
            previousVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM);
            setAlarmVolume(audio.getStreamMaxVolume(AudioManager.STREAM_ALARM));
        }
        try {
            short[] sweep = sweep();
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(SAMPLE_RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(sweep.length * 2).build();
            track.write(sweep, 0, sweep.length);
            track.setLoopPoints(0, sweep.length, -1);
            track.play();
        } catch (RuntimeException e) {
            Util.log("Rescue siren could not start: " + e.getClass().getSimpleName());
        }
    }

    /** One second rising from 1 to 3 kHz and back, where phone speakers and hearing are strongest. */
    private static short[] sweep() {
        short[] samples = new short[SAMPLE_RATE];
        double phase = 0;
        for (int i = 0; i < samples.length; i++) {
            double position = (double) i / samples.length;
            double frequency = 1000 + 2000 * (1 - Math.abs(2 * position - 1));
            phase += 2 * Math.PI * frequency / SAMPLE_RATE;
            samples[i] = (short) (Math.sin(phase) * Short.MAX_VALUE * 0.95);
        }
        return samples;
    }

    private void setAlarmVolume(int volume) {
        AudioManager audio = context.getSystemService(AudioManager.class);
        if (audio == null) return;
        try {
            audio.setStreamVolume(AudioManager.STREAM_ALARM, volume, 0);
        } catch (SecurityException e) {
            Util.log("Alarm volume could not be changed");
        }
    }

    private void startLight() {
        CameraManager manager = context.getSystemService(CameraManager.class);
        if (manager == null) return;
        try {
            for (String id : manager.getCameraIdList()) {
                if (Boolean.TRUE.equals(manager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                    camera = id;
                    blink();
                    return;
                }
            }
        } catch (CameraAccessException | RuntimeException e) {
            Util.log("Rescue light unavailable: " + e.getClass().getSimpleName());
        }
    }

    private void blink() {
        setTorch(!lit);
        handler.postDelayed(blink, BLINK_MS);
    }

    private void setTorch(boolean on) {
        CameraManager manager = context.getSystemService(CameraManager.class);
        if (manager == null) return;
        try {
            manager.setTorchMode(camera, on);
            lit = on;
        } catch (CameraAccessException | RuntimeException e) {
            Util.log("Rescue light unavailable: " + e.getClass().getSimpleName());
        }
    }
}
