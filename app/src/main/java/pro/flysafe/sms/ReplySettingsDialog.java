package pro.flysafe.sms;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ScrollView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.switchmaterial.SwitchMaterial;

import pro.flysafe.sms.util.Util;

/** Reply controls shared by the home screen and the settings dialog. */
final class ReplySettingsDialog {
    private ReplySettingsDialog() {
    }

    static void show(Context ctx, Runnable onChanged) {
        ScrollView scroll = new ScrollView(ctx);
        View root = LayoutInflater.from(ctx).inflate(R.layout.dialog_settings, scroll, false);
        scroll.addView(root);
        bind(root, () -> {});
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.settings_title)
                .setView(scroll)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        dialog.setOnDismissListener(d -> onChanged.run());
        dialog.show();
    }

    // The main screen and the menu edit the same rule, including the roaming condition.
    static void bind(View root, Runnable onChanged) {
        Context ctx = root.getContext();
        SwitchMaterial enabled = root.findViewById(R.id.smsEnabledSwitch);
        SwitchMaterial roaming = root.findViewById(R.id.smsRoamingSwitch);
        enabled.setOnCheckedChangeListener(null);
        roaming.setOnCheckedChangeListener(null);
        enabled.setChecked(Util.getBoolean(ctx, "pref_sms_loc", true));
        roaming.setChecked(Util.getBoolean(ctx, "pref_sms_roaming", true));
        roaming.setEnabled(enabled.isChecked());
        enabled.setOnCheckedChangeListener((button, checked) -> {
            Util.save(ctx, "pref_sms_loc", checked);
            roaming.setEnabled(checked);
            onChanged.run();
        });
        roaming.setOnCheckedChangeListener((button, checked) -> {
            Util.save(ctx, "pref_sms_roaming", checked);
            onChanged.run();
        });
    }
}
