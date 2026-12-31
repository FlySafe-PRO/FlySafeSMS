package pro.flysafe.sms;

import android.content.Context;
import android.os.BatteryManager;
import android.telephony.PhoneNumberUtils;
import android.telephony.TelephonyManager;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import pro.flysafe.sms.util.PrivatePref;
import pro.flysafe.sms.util.Util;

/** Rules are stored only on this phone and cleared on logout. */
final class AutomationRules {
    static final int MAX_CUSTOM = 10;
    private static final String KEY = "automation_rules";

    private AutomationRules() {
    }

    /** The default rule comes first. */
    static List<AutomationRule> load(Context context) {
        ArrayList<AutomationRule> rules = new ArrayList<>();
        AutomationRule standard = new AutomationRule(AutomationRule.DEFAULT_ID);
        rules.add(standard);
        try {
            JSONArray saved = new JSONArray(PrivatePref.getString(context, KEY, "[]"));
            for (int i = 0; i < saved.length(); i++) {
                JSONObject json = saved.getJSONObject(i);
                String id = json.getString("id");
                AutomationRule rule = standard;
                if (!AutomationRule.DEFAULT_ID.equals(id)) {
                    rule = new AutomationRule(id);
                    rule.enabled = json.optBoolean("enabled", false);
                    rule.phone = json.optString("phone");
                    rule.phrase = json.optString("phrase");
                    rule.roaming = json.optBoolean("roaming", true);
                    rules.add(rule);
                }
                rule.minBattery = json.optInt("minBattery");
                rule.battery = json.optBoolean("battery");
                rule.siren = json.optBoolean("siren");
                rule.light = json.optBoolean("light");
            }
        } catch (JSONException e) {
            Util.log("Automation rules could not be read");
        }
        // Existing users keep the roaming choice they already made.
        standard.roaming = Util.getBoolean(context, "pref_sms_roaming", true);
        return rules;
    }

    static AutomationRule find(Context context, String id) {
        for (AutomationRule rule : load(context)) {
            if (rule.id.equals(id)) return rule;
        }
        return null;
    }

    static AutomationRule match(Context context, String sender, String message) {
        for (AutomationRule rule : load(context)) {
            if (rule.enabled && rule.matchesText(message) && PhoneNumberUtils.compare(rule.phone, sender)) {
                return rule;
            }
        }
        return null;
    }

    static boolean hasActiveCustom(Context context) {
        for (AutomationRule rule : load(context)) {
            if (!rule.isDefault() && rule.enabled) return true;
        }
        return false;
    }

    static void save(Context context, AutomationRule changed) {
        List<AutomationRule> rules = load(context);
        boolean replaced = false;
        for (int i = 0; i < rules.size(); i++) {
            if (rules.get(i).id.equals(changed.id)) {
                rules.set(i, changed);
                replaced = true;
            }
        }
        if (!replaced) rules.add(changed);
        if (changed.isDefault()) Util.save(context, "pref_sms_roaming", changed.roaming);
        write(context, rules);
    }

    static void delete(Context context, String id) {
        List<AutomationRule> rules = load(context);
        rules.removeIf(rule -> !rule.isDefault() && rule.id.equals(id));
        write(context, rules);
    }

    private static void write(Context context, List<AutomationRule> rules) {
        JSONArray saved = new JSONArray();
        try {
            for (AutomationRule rule : rules) {
                saved.put(new JSONObject().put("id", rule.id).put("enabled", rule.enabled)
                        .put("phone", rule.phone).put("phrase", rule.phrase)
                        .put("roaming", rule.roaming).put("minBattery", rule.minBattery)
                        .put("battery", rule.battery).put("siren", rule.siren).put("light", rule.light));
            }
            PrivatePref.save(context, KEY, saved.toString());
        } catch (JSONException e) {
            Util.log("Automation rules could not be saved");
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
