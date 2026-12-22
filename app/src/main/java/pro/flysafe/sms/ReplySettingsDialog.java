package pro.flysafe.sms;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.switchmaterial.SwitchMaterial;

import pro.flysafe.sms.util.Util;

/** Automatic reply on/off and roaming, kept off the main screen. */
final class ReplySettingsDialog {
    private ReplySettingsDialog() {
    }

    static void show(Context ctx, Runnable onChanged) {
        View root = LayoutInflater.from(ctx).inflate(R.layout.dialog_settings, null, false);
        SwitchMaterial enabled = root.findViewById(R.id.smsEnabledSwitch);
        SwitchMaterial roaming = root.findViewById(R.id.smsRoamingSwitch);
        enabled.setChecked(Util.getBoolean(ctx, "pref_sms_loc", true));
        roaming.setChecked(Util.getBoolean(ctx, "pref_sms_roaming", true));
        roaming.setEnabled(enabled.isChecked());
        enabled.setOnCheckedChangeListener((button, checked) -> {
            Util.save(ctx, "pref_sms_loc", checked);
            roaming.setEnabled(checked);
        });
        roaming.setOnCheckedChangeListener((button, checked) -> Util.save(ctx, "pref_sms_roaming", checked));
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.settings_title)
                .setView(root)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        dialog.setOnDismissListener(d -> onChanged.run());
        dialog.show();
    }
}
