package pro.flysafe.sms;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.preference.PreferenceManager;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.OnApplyWindowInsetsListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import pro.flysafe.sms.util.PrivatePref;
import pro.flysafe.sms.util.SmsRequestHelper;
import pro.flysafe.sms.util.UpdateChecker;
import pro.flysafe.sms.util.Util;

public class MainActivity extends AppCompatActivity implements ReadinessCheck.Fixer {

    private static final int PERMISSION_REQ = 1010;
    private static final int BACKGROUND_LOCATION_REQ = 1011;
    private static final String PREF_PERMISSIONS_ASKED = "pref_reply_permissions_asked";
    private static final String PREF_BACKGROUND_ASKED = "pref_background_location_asked";
    private static final String[] REPLY_PERMISSIONS = {
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Guard: if no stored session, force login.
        if (PrivatePref.getString(this, "user", "").isEmpty()) {
            startActivity(new android.content.Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        setTitle(R.string.app_name);

        // Opt into edge-to-edge and apply system bar insets manually.
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        applyWindowInsets();

        if (savedInstanceState == null) {
            // Single-screen app: embed the friends + SMS settings fragment.
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragmentContainer, new FriendsFragment())
                    .commit();
        }

        // Request all SMS + location permissions up front to enable auto-replies.
        requestPermissionsIfNeeded();
        UpdateChecker.checkForUpdateIfNeeded(this);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Action bar menu with logout entry.
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_settings) {
            ReplySettingsDialog.show(this, () -> {
                androidx.fragment.app.Fragment fragment =
                        getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
                if (fragment instanceof FriendsFragment) {
                    ((FriendsFragment) fragment).refreshStatus();
                }
            });
            return true;
        }
        if (item.getItemId() == R.id.action_help) {
            startActivity(new Intent(this, HelpActivity.class));
            return true;
        }
        if (item.getItemId() == R.id.action_edit_phone) {
            SmsRequestHelper.promptForPhone(this, null, null);
            return true;
        }
        if (item.getItemId() == R.id.action_logout) {
            confirmLogout();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void confirmLogout() {
        // Confirm before clearing session data.
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout)
                .setMessage(R.string.logout_confirm)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> performLogout())
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void performLogout() {
        // Clear stored session + cached data + local preferences.
        if (!LocalCode.revoke(this)) {
            android.widget.Toast.makeText(this, R.string.code_error, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        PrivatePref.clearAll(this);
        PreferenceManager.getDefaultSharedPreferences(this).edit().clear().apply();
        startActivity(new android.content.Intent(this, LoginActivity.class));
        finish();
    }

    @Override
    public void fix(ReadinessCheck.Action action) {
        switch (action) {
            case GRANT_PERMISSIONS:
                if (replyPermissionsBlocked()) {
                    openAppSettings();
                } else {
                    showReplyDisclosure();
                }
                break;
            case BACKGROUND_LOCATION:
                if (!hasReplyPermissions()) {
                    showReplyDisclosure();
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        && Util.getInt(this, PREF_BACKGROUND_ASKED, 0) < 2) {
                    showBackgroundDisclosure();
                } else {
                    android.widget.Toast.makeText(this,
                            getString(R.string.check_background_settings_hint,
                                    ReadinessCheck.backgroundOptionLabel(this)),
                            android.widget.Toast.LENGTH_LONG).show();
                    openAppSettings();
                }
                break;
            case APP_SETTINGS:
                openAppSettings();
                break;
            case LOCATION_SETTINGS:
                openSettings(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                break;
            case BATTERY_SETTINGS:
                openSettings(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
                break;
            default:
                break;
        }
    }

    private boolean replyPermissionsBlocked() {
        // Android stops showing the prompt after repeated denials; only Settings can grant it then.
        if (!Util.getBoolean(this, PREF_PERMISSIONS_ASKED, false)) {
            return false;
        }
        for (String permission : REPLY_PERMISSIONS) {
            if (!hasPermission(permission)
                    && ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                return false;
            }
        }
        return true;
    }

    private void openAppSettings() {
        openSettings(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", getPackageName(), null)));
    }

    private void openSettings(Intent intent) {
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private void requestPermissionsIfNeeded() {
        if (hasReplyPermissions()) {
            requestBackgroundLocationIfNeeded();
        } else {
            showReplyDisclosure();
        }
    }

    private void showReplyDisclosure() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.emergency_reply_disclosure_title)
                .setMessage(R.string.emergency_reply_disclosure_body)
                .setPositiveButton(R.string.permission_continue, (dialog, which) -> {
                    Util.save(this, PREF_PERMISSIONS_ASKED, true);
                    ActivityCompat.requestPermissions(this, REPLY_PERMISSIONS, PERMISSION_REQ);
                })
                .setNegativeButton(R.string.permission_not_now, null)
                .show();
    }

    private boolean hasReplyPermissions() {
        return hasPermission(Manifest.permission.RECEIVE_SMS)
                && hasPermission(Manifest.permission.SEND_SMS)
                && (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                    || hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION));
    }

    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBackgroundLocationIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }
        if (hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            return;
        }
        showBackgroundDisclosure();
    }

    private void showBackgroundDisclosure() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.enable_background_location)
                .setMessage(getString(R.string.enable_background_location_desc,
                        ReadinessCheck.backgroundOptionLabel(this)))
                .setPositiveButton(R.string.permission_continue, (dialog, which) -> {
                    Util.save(this, PREF_BACKGROUND_ASKED, Util.getInt(this, PREF_BACKGROUND_ASKED, 0) + 1);
                    ActivityCompat.requestPermissions(
                            this,
                            new String[] { Manifest.permission.ACCESS_BACKGROUND_LOCATION },
                            BACKGROUND_LOCATION_REQ
                    );
                })
                .setNegativeButton(R.string.permission_not_now, null)
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQ && hasReplyPermissions()) {
            requestBackgroundLocationIfNeeded();
        }
    }

    private void applyWindowInsets() {
        final OnApplyWindowInsetsListener listener = (view, insets) -> {
            // Keep original padding and add system bar insets without double-applying.
            int[] initial = (int[]) view.getTag(R.id.initial_padding);
            if (initial == null) {
                initial = new int[] {
                        view.getPaddingLeft(),
                        view.getPaddingTop(),
                        view.getPaddingRight(),
                        view.getPaddingBottom()
                };
                view.setTag(R.id.initial_padding, initial);
            }

            int insetLeft = insets.getInsets(WindowInsetsCompat.Type.systemBars()).left;
            int insetTop = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
            int insetRight = insets.getInsets(WindowInsetsCompat.Type.systemBars()).right;
            int insetBottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;

            if (view.getId() == R.id.toolbar) {
                view.setPadding(
                        initial[0] + insetLeft,
                        initial[1] + insetTop,
                        initial[2] + insetRight,
                        initial[3]
                );
            } else if (view.getId() == R.id.fragmentContainer) {
                view.setPadding(
                        initial[0] + insetLeft,
                        initial[1],
                        initial[2] + insetRight,
                        initial[3] + insetBottom
                );
            }

            return insets;
        };

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.toolbar), listener);
    }
}
