package pro.flysafe.sms;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

import java.util.UUID;

import pro.flysafe.sms.util.Util;

public class SmsReplyResultReceiver extends BroadcastReceiver {
    static PendingIntent callback(Context context) {
        Intent intent = new Intent(context, SmsReplyResultReceiver.class)
                .setData(Uri.fromParts("flysafe-sms-sent", UUID.randomUUID().toString(), null));
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_ONE_SHOT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        int result = getResultCode();
        if (result == Activity.RESULT_OK) {
            Util.log("Android reported emergency SMS segment sent");
        } else {
            Util.log("Android reported emergency SMS send failure, result=" + result);
        }
    }
}
