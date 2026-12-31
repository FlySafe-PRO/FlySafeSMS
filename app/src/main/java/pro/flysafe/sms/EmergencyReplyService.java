package pro.flysafe.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.telephony.SubscriptionManager;

import androidx.core.app.NotificationCompat;

import java.util.ArrayList;

import pro.flysafe.sms.util.Util;

public class EmergencyReplyService extends Service {
    private static final String CHANNEL_ID = "emergency_sms_location";
    private static final int NOTIFICATION_ID = 1;
    private static final String PHONE = "phone";
    private static final String SUBSCRIPTION = "subscription";
    private static final String UID = "uid";
    private static final String CODE = "code";
    private static final String FRESH = "fresh";
    private static final String ACTION_STOP_ALARM = "pro.flysafe.sms.STOP_ALARM";

    private final ArrayList<LocationResponder> requests = new ArrayList<>();
    private final RescueAlarm alarm = new RescueAlarm(this, this::onAlarmStopped);
    private int latestStartId;

    static Intent newIntent(Context context, String phone, int subscription, String uid, String code,
                            boolean fresh) {
        return new Intent(context, EmergencyReplyService.class)
                .putExtra(PHONE, phone)
                .putExtra(SUBSCRIPTION, subscription)
                .putExtra(UID, uid)
                .putExtra(CODE, code)
                .putExtra(FRESH, fresh);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        latestStartId = startId;
        if (intent == null) {
            stopWhenIdle();
            return START_NOT_STICKY;
        }
        if (ACTION_STOP_ALARM.equals(intent.getAction())) {
            alarm.stop();
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        String phone = intent.getStringExtra(PHONE);
        String uid = intent.getStringExtra(UID);
        String code = intent.getStringExtra(CODE);
        int subscription = intent.getIntExtra(SUBSCRIPTION, SubscriptionManager.INVALID_SUBSCRIPTION_ID);
        AutomationRule rule = AutomationRules.find(this,
                SmsRequest.RULE.equals(uid) ? code : AutomationRule.DEFAULT_ID);
        try {
            startForeground(NOTIFICATION_ID, notification());
        } catch (IllegalStateException | SecurityException e) {
            Util.log("Emergency location service could not start in the foreground");
            if (rule != null && SmsReceiver.canReply(this) && SmsReceiver.isAuthorized(this, uid, code)) {
                SmsReceiver.sendLocation(this, phone, subscription, LocationResponder.lastKnown(this), rule);
            }
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        if (rule == null || !SmsReceiver.canReply(this) || !SmsReceiver.isAuthorized(this, uid, code)) {
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        if (rule.hasAlarm()) {
            alarm.start(rule.siren, rule.light);
            showNotification();
        }
        if (!intent.getBooleanExtra(FRESH, true)) {
            SmsReceiver.sendLocation(this, phone, subscription, LocationResponder.lastKnown(this), rule);
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        LocationResponder responder = new LocationResponder(this, location -> {
            if (SmsReceiver.canReply(this) && SmsReceiver.isAuthorized(this, uid, code)) {
                SmsReceiver.sendLocation(this, phone, subscription, location, rule);
            }
            requests.removeIf(request -> request.isFinished());
            stopWhenIdle();
        });
        requests.add(responder);
        responder.start();
        return START_NOT_STICKY;
    }

    private void onAlarmStopped() {
        if (!requests.isEmpty()) showNotification();
        stopWhenIdle();
    }

    private void showNotification() {
        startForeground(NOTIFICATION_ID, notification());
    }

    private void stopWhenIdle() {
        if (requests.isEmpty() && !alarm.isRunning()) {
            stopSelfResult(latestStartId);
        }
    }

    private Notification notification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    getString(R.string.sms_settings_title), NotificationManager.IMPORTANCE_LOW));
        }
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(getString(alarm.isRunning() ? R.string.alarm_in_progress
                        : R.string.emergency_reply_in_progress))
                .setLocalOnly(true)
                .setOngoing(true);
        if (alarm.isRunning()) {
            builder.addAction(0, getString(R.string.alarm_stop), PendingIntent.getService(this, 0,
                    new Intent(this, EmergencyReplyService.class).setAction(ACTION_STOP_ALARM),
                    PendingIntent.FLAG_IMMUTABLE));
        }
        return builder.build();
    }

    @Override
    public void onDestroy() {
        for (LocationResponder request : requests) {
            request.cancel();
        }
        requests.clear();
        alarm.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
