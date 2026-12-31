package pro.flysafe.sms;

import android.Manifest;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Build;
import android.provider.Telephony;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.telephony.SubscriptionManager;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;

import pro.flysafe.sms.model.Friend;
import pro.flysafe.sms.util.PrivatePref;
import pro.flysafe.sms.util.Util;

public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())
                || !canReply(context)) {
            return;
        }

        try {
            SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
            if (messages == null || messages.length == 0 || messages[0] == null) {
                return;
            }

            String sender = messages[0].getOriginatingAddress();
            if (Util.isEmpty(sender)) {
                return;
            }

            StringBuilder body = new StringBuilder();
            for (SmsMessage message : messages) {
                if (message == null || message.getMessageBody() == null
                        || !sender.equals(message.getOriginatingAddress())) {
                    return;
                }
                body.append(message.getMessageBody());
            }

            SmsRequest request = SmsRequest.parse(body.toString());
            if (request == null) {
                AutomationRule custom = AutomationRules.match(context, sender, body.toString());
                if (custom == null) {
                    return;
                }
                request = SmsRequest.forRule(custom.id);
                // Reply to the number the pilot entered, never to a similar one.
                sender = custom.phone;
            }
            if (!isAuthorized(context, request.uid, request.code)) {
                Util.log("Emergency SMS request rejected by sharing settings");
                return;
            }
            AutomationRule rule = AutomationRules.find(context, request.ruleId());
            if (rule == null || !AutomationRules.conditionsMet(context, rule)) {
                Util.log("Emergency SMS request does not meet the rule's conditions");
                return;
            }

            int subscriptionId = intent.getIntExtra(SubscriptionManager.EXTRA_SUBSCRIPTION_INDEX,
                    intent.getIntExtra("subscription", SubscriptionManager.INVALID_SUBSCRIPTION_ID));
            boolean fresh = !"LastKnownLocation".equals(request.type);
            if (!fresh && !rule.hasAlarm()) {
                sendLocation(context, sender, subscriptionId, LocationResponder.lastKnown(context), rule);
                return;
            }

            try {
                ContextCompat.startForegroundService(context,
                        EmergencyReplyService.newIntent(context, sender, subscriptionId, request.uid, request.code, fresh));
            } catch (IllegalStateException | SecurityException e) {
                Util.log("Android prevented starting a fresh emergency location fix");
                sendLocation(context, sender, subscriptionId, LocationResponder.lastKnown(context), rule);
            }
        } catch (RuntimeException e) {
            Util.log("Emergency SMS request failed: " + e.getClass().getSimpleName());
        }
    }

    static boolean canReply(Context context) {
        return Util.getBoolean(context, "pref_sms_loc", true)
                && !PrivatePref.getString(context, "user", "").isEmpty()
                && ContextCompat.checkSelfPermission(context, Manifest.permission.SEND_SMS)
                    == PackageManager.PERMISSION_GRANTED;
    }

    static boolean isAuthorized(Context context, String uid, String code) {
        if (SmsRequest.RULE.equals(uid)) {
            AutomationRule rule = AutomationRules.find(context, code);
            return rule != null && !rule.isDefault() && rule.enabled;
        }
        if (SmsRequest.LOCAL.equals(uid)) {
            return code != null && code.equals(LocalCode.read(context));
        }
        try {
            JSONArray cached = new JSONArray(PrivatePref.getString(context, FriendsFragment.CACHE_KEY, "[]"));
            for (Friend friend : Friend.getArray(cached)) {
                if (friend.loc && friend.uid.equals(uid) && friend.lockey.equals(code)) {
                    return true;
                }
            }
        } catch (JSONException e) {
            Util.log("Emergency SMS contact cache could not be read");
        }
        return false;
    }

    static void sendLocation(Context context, String phone, int subscriptionId, Location location,
                             AutomationRule rule) {
        if (location == null) {
            Util.log("Emergency SMS reply skipped: no location available");
            return;
        }

        try {
            SmsManager sms;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SmsManager defaultManager = context.getSystemService(SmsManager.class);
                sms = subscriptionId >= 0 ? defaultManager.createForSubscriptionId(subscriptionId) : defaultManager;
            } else {
                sms = subscriptionId >= 0 ? SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
                        : SmsManager.getDefault();
            }
            String text = SmsFormatter.formatReply(location, rule.battery ? AutomationRules.charge(context) : -1);
            ArrayList<String> parts = sms.divideMessage(text);
            if (parts.size() == 1) {
                sms.sendTextMessage(phone, null, text, SmsReplyResultReceiver.callback(context), null);
            } else {
                ArrayList<PendingIntent> callbacks = new ArrayList<>();
                for (int i = 0; i < parts.size(); i++) {
                    callbacks.add(SmsReplyResultReceiver.callback(context));
                }
                sms.sendMultipartTextMessage(phone, null, parts, callbacks, null);
            }
            Util.log("Emergency SMS location reply submitted to Android");
        } catch (RuntimeException e) {
            Util.log("Emergency SMS reply failed: " + e.getClass().getSimpleName());
        }
    }
}
