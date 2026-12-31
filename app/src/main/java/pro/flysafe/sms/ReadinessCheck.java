package pro.flysafe.sms;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.PowerManager;
import android.telephony.TelephonyManager;

import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;

import java.util.ArrayList;
import java.util.List;

import pro.flysafe.sms.util.Util;

/** Checks every condition the phone needs to answer an SMS location request. */
final class ReadinessCheck {
    enum Level { BLOCKER, WARNING, INFO }

    enum Action { NONE, ALLOW_ROAMING, GRANT_PERMISSIONS, BACKGROUND_LOCATION,
        APP_SETTINGS, LOCATION_SETTINGS, BATTERY_SETTINGS }

    interface Fixer {
        void fix(Action action);
    }

    static final class Issue {
        final Level level;
        final CharSequence title;
        final CharSequence body;
        final int actionLabel;
        final Action action;

        Issue(Level level, CharSequence title, CharSequence body, int actionLabel, Action action) {
            this.level = level;
            this.title = title;
            this.body = body;
            this.actionLabel = actionLabel;
            this.action = action;
        }
    }

    private ReadinessCheck() {
    }

    static List<Issue> check(Context ctx, boolean friendCanRequest) {
        ArrayList<Issue> issues = new ArrayList<>();
        boolean repliesOn = Util.getBoolean(ctx, "pref_sms_loc", true);

        if (!ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TELEPHONY)) {
            issues.add(issue(ctx, Level.BLOCKER, R.string.check_no_sms_title, R.string.check_no_sms_body,
                    0, Action.NONE));
        }
        if (!repliesOn) {
            issues.add(issue(ctx, Level.BLOCKER, R.string.check_replies_off_title, R.string.check_replies_off_body,
                    0, Action.NONE));
            return issues;
        }
        boolean sms = granted(ctx, Manifest.permission.RECEIVE_SMS) && granted(ctx, Manifest.permission.SEND_SMS);
        if (!sms) {
            issues.add(issue(ctx, Level.BLOCKER, R.string.check_sms_permission_title,
                    R.string.check_sms_permission_body, R.string.check_permission_action, Action.GRANT_PERMISSIONS));
        }

        boolean fine = granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION);
        boolean coarse = granted(ctx, Manifest.permission.ACCESS_COARSE_LOCATION);
        if (sms && !fine && !coarse) {
            issues.add(new Issue(Level.BLOCKER, ctx.getString(R.string.check_location_permission_title),
                    ctx.getString(R.string.check_location_permission_body, backgroundOptionLabel(ctx)),
                    R.string.check_permission_action, Action.GRANT_PERMISSIONS));
        } else if (sms && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                && !granted(ctx, Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            issues.add(new Issue(Level.BLOCKER,
                    ctx.getString(R.string.check_background_title, backgroundOptionLabel(ctx)),
                    ctx.getString(R.string.check_background_body, backgroundOptionLabel(ctx)),
                    R.string.check_background_action, Action.BACKGROUND_LOCATION));
        }

        LocationManager locationManager = ctx.getSystemService(LocationManager.class);
        if (locationManager != null && !LocationManagerCompat.isLocationEnabled(locationManager)) {
            issues.add(issue(ctx, Level.BLOCKER, R.string.check_location_off_title, R.string.check_location_off_body,
                    R.string.check_location_off_action, Action.LOCATION_SETTINGS));
        }

        TelephonyManager telephony = ctx.getSystemService(TelephonyManager.class);
        if (telephony != null && telephony.isNetworkRoaming()
                && !Util.getBoolean(ctx, "pref_sms_roaming", true)) {
            issues.add(issue(ctx, Level.BLOCKER, R.string.check_roaming_title, R.string.check_roaming_body,
                    R.string.check_roaming_action, Action.ALLOW_ROAMING));
        }

        if (coarse && !fine) {
            issues.add(issue(ctx, Level.WARNING, R.string.check_precise_title, R.string.check_precise_body,
                    R.string.check_open_settings_action, Action.APP_SETTINGS));
        }

        PowerManager power = ctx.getSystemService(PowerManager.class);
        if (power != null && !power.isIgnoringBatteryOptimizations(ctx.getPackageName())) {
            issues.add(issue(ctx, Level.WARNING, R.string.check_battery_title, R.string.check_battery_body,
                    R.string.check_battery_action, Action.BATTERY_SETTINGS));
        }

        if (!friendCanRequest && LocalCode.read(ctx) == null && !AutomationRules.hasActiveCustom(ctx)) {
            issues.add(issue(ctx, Level.INFO, R.string.check_nobody_title, R.string.check_nobody_body,
                    0, Action.NONE));
        }
        return issues;
    }

    static boolean hasBlocker(List<Issue> issues) {
        for (Issue issue : issues) {
            if (issue.level == Level.BLOCKER) {
                return true;
            }
        }
        return false;
    }

    static CharSequence backgroundOptionLabel(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            CharSequence label = ctx.getPackageManager().getBackgroundPermissionOptionLabel();
            if (label != null && label.length() > 0) {
                return label;
            }
        }
        return ctx.getString(R.string.background_location_option);
    }

    private static Issue issue(Context ctx, Level level, int title, int body, int actionLabel, Action action) {
        return new Issue(level, ctx.getString(title), ctx.getString(body), actionLabel, action);
    }

    private static boolean granted(Context ctx, String permission) {
        return ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED;
    }
}
