package pro.flysafe.sms;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;

/** Edits one rule: conditions and actions. */
final class RuleDialog {
    private static final int[] CHARGES = {0, 15, 30, 50};

    private RuleDialog() {
    }

    static void show(Context ctx, AutomationRule rule, Runnable onChanged) {
        View root = LayoutInflater.from(ctx).inflate(R.layout.dialog_rule, null, false);
        Spinner charge = root.findViewById(R.id.ruleBattery);
        CompoundButton roaming = root.findViewById(R.id.ruleRoaming);
        CompoundButton battery = root.findViewById(R.id.ruleBatteryReply);
        CompoundButton siren = root.findViewById(R.id.ruleSiren);
        CompoundButton light = root.findViewById(R.id.ruleLight);
        List<String> labels = new ArrayList<>();
        int selected = 0;
        for (int i = 0; i < CHARGES.length; i++) {
            labels.add(chargeLabel(ctx, CHARGES[i]));
            if (CHARGES[i] == rule.minBattery) selected = i;
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(ctx, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        charge.setAdapter(adapter);
        charge.setSelection(selected);
        roaming.setChecked(rule.roaming);
        battery.setChecked(rule.battery);
        siren.setChecked(rule.siren);
        light.setChecked(rule.light);

        new AlertDialog.Builder(ctx)
                .setTitle(R.string.rule_edit)
                .setView(root)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.rule_save, (dialog, which) -> {
                    rule.minBattery = CHARGES[Math.max(0, charge.getSelectedItemPosition())];
                    rule.roaming = roaming.isChecked();
                    rule.battery = battery.isChecked();
                    rule.siren = siren.isChecked();
                    rule.light = light.isChecked();
                    AutomationRules.save(ctx, rule);
                    onChanged.run();
                })
                .show();
    }

    /** When, If and Then on separate lines. */
    static String summary(Context ctx, AutomationRule rule) {
        List<String> conditions = new ArrayList<>();
        conditions.add(chargeLabel(ctx, rule.minBattery));
        if (!rule.roaming) conditions.add(ctx.getString(R.string.rule_no_roaming));
        List<String> actions = new ArrayList<>();
        actions.add(ctx.getString(R.string.rule_action_location));
        if (rule.battery) actions.add(ctx.getString(R.string.rule_action_battery));
        if (rule.siren) actions.add(ctx.getString(R.string.rule_action_siren));
        if (rule.light) actions.add(ctx.getString(R.string.rule_action_light));
        return ctx.getString(R.string.rule_when) + ": " + ctx.getString(R.string.rule_when_default)
                + "\n" + ctx.getString(R.string.rule_if) + ": " + String.join(" · ", conditions)
                + "\n" + ctx.getString(R.string.rule_then) + ": " + String.join(" · ", actions);
    }

    private static String chargeLabel(Context ctx, int charge) {
        return charge == 0 ? ctx.getString(R.string.rule_battery_any)
                : ctx.getString(R.string.rule_battery_min, charge);
    }
}
