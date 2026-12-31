package pro.flysafe.sms;

import android.Manifest;

/** One disclosure and one Android permission group per step. */
enum ReplyPermission {
    SMS(1010, "pref_sms_asked", Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS),
    LOCATION(1012, "pref_location_asked", Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION),
    // The string constant is safe to load on older phones. next() skips this group before API 29.
    @android.annotation.SuppressLint("InlinedApi")
    BACKGROUND(1011, "pref_background_asked", Manifest.permission.ACCESS_BACKGROUND_LOCATION);

    final int requestCode;
    final String askedKey;
    final String[] permissions;

    ReplyPermission(int requestCode, String askedKey, String... permissions) {
        this.requestCode = requestCode;
        this.askedKey = askedKey;
        this.permissions = permissions;
    }

    static ReplyPermission next(boolean receive, boolean send, boolean fine, boolean coarse,
                                boolean needsBackground, boolean background) {
        if (!receive || !send) return SMS;
        if (!fine && !coarse) return LOCATION;
        if (needsBackground && !background) return BACKGROUND;
        return null;
    }

    // Only advance after a successful grant. Cancellation or denial ends this attempt.
    static boolean shouldContinue(int requestCode, int resultCount, ReplyPermission next) {
        if (resultCount == 0 || next == null) return false;
        return (requestCode == SMS.requestCode && next != SMS)
                || (requestCode == LOCATION.requestCode && next == BACKGROUND);
    }
}
