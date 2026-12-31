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

        // Only a user enabling replies or tapping a readiness action starts setup.
        UpdateChecker.checkForUpdateIfNeeded(this);
    }

    @Override
    protected void onStart() {
        super.onStart();
        RescueAlarm.stopActive();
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
            boolean wasOn = Util.getBoolean(this, "pref_sms_loc", true);
            ReplySettingsDialog.show(this, () -> {
                androidx.fragment.app.Fragment fragment =
                        getSupportFragmentManager().findFragmentById(R.id.fragmentContainer);
                if (fragment instanceof FriendsFragment) {
                    ((FriendsFragment) fragment).refreshStatus();
                }
                if (!wasOn) explainNextPermission();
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
            case BACKGROUND_LOCATION:
                explainNextPermission();
                break;
            case APP_SETTINGS:
                // Upgrading approximate to precise location also needs a disclosure.
                showDisclosure(ReplyPermission.LOCATION, true);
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

    private boolean hasPermission(String permission) {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED;
    }

    private ReplyPermission nextPermission() {
        boolean needsBackground = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q;
        return ReplyPermission.next(hasPermission(Manifest.permission.RECEIVE_SMS),
                hasPermission(Manifest.permission.SEND_SMS),
                hasPermission(Manifest.permission.ACCESS_FINE_LOCATION),
                hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION),
                needsBackground, needsBackground && hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION));
    }

    private boolean requiresSettings(ReplyPermission step) {
        if (!Util.getBoolean(this, step.askedKey, false)) return false;
        for (String permission : step.permissions) {
            if (!hasPermission(permission) && ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                return false;
            }
        }
        return true;
    }

    private void explainNextPermission() {
        ReplyPermission step = nextPermission();
        if (step != null && Util.getBoolean(this, "pref_sms_loc", true)) {
            showDisclosure(step, requiresSettings(step));
        }
    }

    private void showDisclosure(ReplyPermission step, boolean settings) {
        int title;
        String body;
        switch (step) {
            case SMS:
                title = R.string.emergency_reply_disclosure_title;
                body = getString(R.string.emergency_reply_disclosure_body);
                break;
            case LOCATION:
                title = R.string.location_disclosure_title;
                body = getString(R.string.location_disclosure_body);
                break;
            case BACKGROUND:
                title = R.string.enable_background_location;
                body = getString(R.string.location_disclosure_body) + "\n\n"
                        + getString(settings ? R.string.check_background_settings_hint
                                : R.string.enable_background_location_desc,
                                ReadinessCheck.backgroundOptionLabel(this));
                break;
            default:
                return;
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(body)
                .setNegativeButton(R.string.permission_not_now, null)
                .setPositiveButton(settings ? R.string.check_open_settings_action : R.string.permission_continue,
                        (dialog, which) -> {
                            if (settings) {
                                openAppSettings();
                            } else if (step == nextPermission()) {
                                Util.save(this, step.askedKey, true);
                                ActivityCompat.requestPermissions(this, step.permissions, step.requestCode);
                            }
                        })
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (ReplyPermission.shouldContinue(requestCode, grantResults.length, nextPermission())) {
            explainNextPermission();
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
