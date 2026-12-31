package pro.flysafe.sms;

import android.content.Context;
import android.os.BatteryManager;
import android.telephony.TelephonyManager;

import org.json.JSONException;
import org.json.JSONObject;

import pro.flysafe.sms.util.PrivatePref;
import pro.flysafe.sms.util.Util;

/** The rule is stored only on this phone and cleared on logout. */
final class AutomationRules {
    private static final String KEY = "automation_rule";

    private AutomationRules() {
    }

    static AutomationRule load(Context context) {
        AutomationRule rule = new AutomationRule();
        try {
            JSONObject json = new JSONObject(PrivatePref.getString(context, KEY, "{}"));
            rule.minBattery = json.optInt("minBattery");
            rule.battery = json.optBoolean("battery");
            rule.siren = json.optBoolean("siren");
            rule.light = json.optBoolean("light");
        } catch (JSONException e) {
            Util.log("Automation rule could not be read");
        }
        // Existing users keep the roaming choice they already made.
        rule.roaming = Util.getBoolean(context, "pref_sms_roaming", true);
        return rule;
    }

    static void save(Context context, AutomationRule rule) {
        try {
            PrivatePref.save(context, KEY, new JSONObject().put("minBattery", rule.minBattery)
                    .put("battery", rule.battery).put("siren", rule.siren).put("light", rule.light).toString());
            Util.save(context, "pref_sms_roaming", rule.roaming);
        } catch (JSONException e) {
            Util.log("Automation rule could not be saved");
        }
    }

    static boolean conditionsMet(Context context, AutomationRule rule) {
        TelephonyManager telephony = context.getSystemService(TelephonyManager.class);
        return rule.conditionsMet(telephony != null && telephony.isNetworkRoaming(), charge(context));
    }

    /** Battery charge in percent, or -1 if Android does not report it. */
    static int charge(Context context) {
        BatteryManager manager = context.getSystemService(BatteryManager.class);
        int charge = manager == null ? -1 : manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        return charge >= 0 && charge <= 100 ? charge : -1;
    }
}
