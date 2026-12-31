package pro.flysafe.sms;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.Spinner;

import androidx.appcompat.app.AlertDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Edits one rule: trigger, conditions and actions. */
final class RuleDialog {
    private static final int[] CHARGES = {0, 15, 30, 50};

    private RuleDialog() {
    }

    static void add(Context ctx, Runnable onChanged) {
        show(ctx, new AutomationRule(UUID.randomUUID().toString()), true, onChanged);
    }

    static void edit(Context ctx, AutomationRule rule, Runnable onChanged) {
        show(ctx, rule, false, onChanged);
    }

    private static void show(Context ctx, AutomationRule rule, boolean isNew, Runnable onChanged) {
        View root = LayoutInflater.from(ctx).inflate(R.layout.dialog_rule, null, false);
        EditText phone = root.findViewById(R.id.rulePhone);
        EditText phrase = root.findViewById(R.id.rulePhrase);
        Spinner charge = root.findViewById(R.id.ruleBattery);
        CompoundButton roaming = root.findViewById(R.id.ruleRoaming);
        CompoundButton battery = root.findViewById(R.id.ruleBatteryReply);
        CompoundButton siren = root.findViewById(R.id.ruleSiren);
        CompoundButton light = root.findViewById(R.id.ruleLight);

        root.findViewById(R.id.defaultTrigger).setVisibility(rule.isDefault() ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.customTrigger).setVisibility(rule.isDefault() ? View.GONE : View.VISIBLE);
        phone.setText(rule.phone);
        phrase.setText(rule.phrase);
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

        AlertDialog.Builder builder = new AlertDialog.Builder(ctx)
                .setTitle(isNew ? R.string.rule_new : R.string.rule_edit)
                .setView(root)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.rule_save, null);
        if (!isNew && !rule.isDefault()) {
            builder.setNeutralButton(R.string.rule_delete, (d, which) -> {
                AutomationRules.delete(ctx, rule.id);
                onChanged.run();
            });
        }
        AlertDialog dialog = builder.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!rule.isDefault()) {
                String number = AutomationRule.normalizePhone(phone.getText().toString());
                String text = AutomationRule.normalizePhrase(phrase.getText().toString());
                if (!AutomationRule.isValidPhone(number)) {
                    phone.setError(ctx.getString(R.string.sms_enter_phone_invalid));
                    phone.requestFocus();
                    return;
                }
                if (!AutomationRule.isValidPhrase(text)) {
                    phrase.setError(ctx.getString(R.string.rule_phrase_invalid,
                            AutomationRule.MIN_PHRASE, AutomationRule.MAX_PHRASE));
                    phrase.requestFocus();
                    return;
                }
                rule.phone = number;
                rule.phrase = text;
            }
            rule.minBattery = CHARGES[Math.max(0, charge.getSelectedItemPosition())];
            rule.roaming = roaming.isChecked();
            rule.battery = battery.isChecked();
            rule.siren = siren.isChecked();
            rule.light = light.isChecked();
            AutomationRules.save(ctx, rule);
            dialog.dismiss();
            onChanged.run();
        });
    }

    static String name(Context ctx, AutomationRule rule) {
        return rule.isDefault() ? ctx.getString(R.string.rule_default_name) : "“" + rule.phrase + "”";
    }

    /** When, If and Then on separate lines. */
    static String summary(Context ctx, AutomationRule rule) {
        String when = rule.isDefault() ? ctx.getString(R.string.rule_when_default)
                : ctx.getString(R.string.rule_when_custom, rule.phone, rule.phrase);
        List<String> conditions = new ArrayList<>();
        conditions.add(chargeLabel(ctx, rule.minBattery));
        if (!rule.roaming) conditions.add(ctx.getString(R.string.rule_no_roaming));
        List<String> actions = new ArrayList<>();
        actions.add(ctx.getString(R.string.rule_action_location));
        if (rule.battery) actions.add(ctx.getString(R.string.rule_action_battery));
        if (rule.siren) actions.add(ctx.getString(R.string.rule_action_siren));
        if (rule.light) actions.add(ctx.getString(R.string.rule_action_light));
        return ctx.getString(R.string.rule_when) + ": " + when
                + "\n" + ctx.getString(R.string.rule_if) + ": " + String.join(" · ", conditions)
                + "\n" + ctx.getString(R.string.rule_then) + ": " + String.join(" · ", actions);
    }

    private static String chargeLabel(Context ctx, int charge) {
        return charge == 0 ? ctx.getString(R.string.rule_battery_any)
                : ctx.getString(R.string.rule_battery_min, charge);
    }
}
