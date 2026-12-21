package pro.flysafe.sms;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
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

    private final ArrayList<LocationResponder> requests = new ArrayList<>();
    private int latestStartId;

    static Intent newIntent(Context context, String phone, int subscription, String uid, String code) {
        return new Intent(context, EmergencyReplyService.class)
                .putExtra(PHONE, phone)
                .putExtra(SUBSCRIPTION, subscription)
                .putExtra(UID, uid)
                .putExtra(CODE, code);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        latestStartId = startId;
        if (intent == null) {
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        String phone = intent.getStringExtra(PHONE);
        String uid = intent.getStringExtra(UID);
        String code = intent.getStringExtra(CODE);
        int subscription = intent.getIntExtra(SUBSCRIPTION, SubscriptionManager.INVALID_SUBSCRIPTION_ID);
        try {
            startForeground(NOTIFICATION_ID, notification());
        } catch (IllegalStateException | SecurityException e) {
            Util.log("Emergency location service could not start in the foreground");
            if (SmsReceiver.canReply(this) && SmsReceiver.isAuthorized(this, uid, code)) {
                SmsReceiver.sendLocation(this, phone, subscription, LocationResponder.lastKnown(this));
            }
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        if (!SmsReceiver.canReply(this) || !SmsReceiver.isAuthorized(this, uid, code)) {
            stopWhenIdle();
            return START_NOT_STICKY;
        }

        LocationResponder responder = new LocationResponder(this, location -> {
            if (SmsReceiver.canReply(this) && SmsReceiver.isAuthorized(this, uid, code)) {
                SmsReceiver.sendLocation(this, phone, subscription, location);
            }
            requests.removeIf(request -> request.isFinished());
            stopWhenIdle();
        });
        requests.add(responder);
        responder.start();
        return START_NOT_STICKY;
    }

    private void stopWhenIdle() {
        if (requests.isEmpty()) {
            stopSelfResult(latestStartId);
        }
    }

    private Notification notification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    getString(R.string.sms_settings_title), NotificationManager.IMPORTANCE_LOW));
        }
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(getString(R.string.emergency_reply_in_progress))
                .setLocalOnly(true)
                .setOngoing(true)
                .build();
    }

    @Override
    public void onDestroy() {
        for (LocationResponder request : requests) {
            request.cancel();
        }
        requests.clear();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
