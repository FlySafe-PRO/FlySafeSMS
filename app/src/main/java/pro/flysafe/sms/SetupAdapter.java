package pro.flysafe.sms;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.List;

import pro.flysafe.sms.util.Util;

/** Reply controls, readiness and the private code stay above the friends list. */
final class SetupAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final View.OnClickListener addFriend;
    private final ReadinessCheck.Fixer fixer;
    private boolean hasFriends = true;
    private boolean friendCanRequest = true;

    SetupAdapter(View.OnClickListener addFriend, ReadinessCheck.Fixer fixer) {
        this.addFriend = addFriend;
        this.fixer = fixer;
    }

    void setFriendState(boolean hasFriends, boolean friendCanRequest) {
        this.hasFriends = hasFriends;
        this.friendCanRequest = friendCanRequest;
        notifyItemChanged(0);
    }

    @Override public int getItemCount() { return 1; }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_setup, parent, false);
        return new RecyclerView.ViewHolder(view) {};
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        View root = holder.itemView;
        Context ctx = root.getContext();
        boolean wasOn = Util.getBoolean(ctx, "pref_sms_loc", true);
        ReplySettingsDialog.bind(root, () -> {
            notifyItemChanged(0);
            if (!wasOn && Util.getBoolean(ctx, "pref_sms_loc", true)) {
                fixer.fix(ReadinessCheck.Action.GRANT_PERMISSIONS);
            }
        });
        ((TextView) root.findViewById(R.id.codeState)).setText(
                LocalCode.read(ctx) == null ? R.string.code_row_off : R.string.code_row_on);
        root.findViewById(R.id.openCode).setOnClickListener(v -> CodeDialog.show(ctx, () -> notifyItemChanged(0)));
        root.findViewById(R.id.addFriend).setOnClickListener(addFriend);
        root.findViewById(R.id.friendsHint).setVisibility(hasFriends ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.noFriends).setVisibility(hasFriends ? View.GONE : View.VISIBLE);
        showStatus(root);
        showRules(root);
    }

    private void showRules(View root) {
        Context ctx = root.getContext();
        Runnable refresh = () -> notifyItemChanged(0);
        List<AutomationRule> rules = AutomationRules.load(ctx);
        LinearLayout container = root.findViewById(R.id.rules);
        container.removeAllViews();
        for (AutomationRule rule : rules) {
            View row = LayoutInflater.from(ctx).inflate(R.layout.row_rule, container, false);
            String name = RuleDialog.name(ctx, rule);
            ((TextView) row.findViewById(R.id.ruleName)).setText(name);
            ((TextView) row.findViewById(R.id.ruleSummary)).setText(RuleDialog.summary(ctx, rule));
            CompoundButton toggle = row.findViewById(R.id.ruleSwitch);
            toggle.setVisibility(rule.isDefault() ? View.GONE : View.VISIBLE);
            row.findViewById(R.id.ruleChevron).setVisibility(rule.isDefault() ? View.VISIBLE : View.GONE);
            toggle.setContentDescription(name);
            toggle.setChecked(rule.enabled);
            toggle.setOnCheckedChangeListener((button, checked) -> {
                rule.enabled = checked;
                AutomationRules.save(ctx, rule);
                root.post(refresh);
            });
            row.setOnClickListener(v -> RuleDialog.edit(ctx, rule, refresh));
            container.addView(row);
        }
        root.findViewById(R.id.addRule).setOnClickListener(v -> {
            if (rules.size() > AutomationRules.MAX_CUSTOM) {
                Toast.makeText(ctx, ctx.getString(R.string.rule_limit, AutomationRules.MAX_CUSTOM),
                        Toast.LENGTH_LONG).show();
            } else {
                RuleDialog.add(ctx, refresh);
            }
        });
    }

    private void showStatus(View root) {
        Context ctx = root.getContext();
        List<ReadinessCheck.Issue> issues = ReadinessCheck.check(ctx, friendCanRequest);
        boolean blocked = ReadinessCheck.hasBlocker(issues);

        // The headline only appears when something is wrong; the green card speaks for itself.
        TextView headline = root.findViewById(R.id.statusHeadline);
        headline.setVisibility(blocked ? View.VISIBLE : View.GONE);
        headline.setText(R.string.status_not_ready);
        headline.setTextColor(ContextCompat.getColor(ctx, R.color.sms_warning_text));

        LinearLayout container = root.findViewById(R.id.issues);
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(ctx);
        if (!blocked && (friendCanRequest || LocalCode.read(ctx) != null
                || AutomationRules.hasActiveCustom(ctx))) {
            container.addView(issueCard(inflater, container, new ReadinessCheck.Issue(ReadinessCheck.Level.INFO,
                    ctx.getString(R.string.check_ok_title), ctx.getString(R.string.check_ok_body),
                    0, ReadinessCheck.Action.NONE), true));
        }
        for (ReadinessCheck.Issue issue : issues) {
            container.addView(issueCard(inflater, container, issue, false));
        }
    }

    private View issueCard(LayoutInflater inflater, ViewGroup parent, ReadinessCheck.Issue issue, boolean ok) {
        Context ctx = parent.getContext();
        View card = inflater.inflate(R.layout.row_issue, parent, false);
        int bg;
        int border;
        int text;
        int icon;
        if (ok) {
            bg = R.color.sms_ok_bg;
            border = R.color.sms_ok_border;
            text = R.color.sms_ok_text;
            icon = R.drawable.ic_check_circle_24;
        } else if (issue.level == ReadinessCheck.Level.INFO) {
            bg = R.color.sms_info_bg;
            border = R.color.sms_info_border;
            text = R.color.sms_info_text;
            icon = R.drawable.ic_info_24;
        } else {
            bg = R.color.sms_warning_bg;
            border = R.color.sms_warning_border;
            text = R.color.sms_warning_text;
            icon = R.drawable.ic_warning_24;
        }
        MaterialCardView cardView = (MaterialCardView) card;
        cardView.setCardBackgroundColor(ContextCompat.getColor(ctx, bg));
        cardView.setStrokeColor(ContextCompat.getColor(ctx, border));
        if (issue.level == ReadinessCheck.Level.BLOCKER) {
            cardView.setStrokeWidth(ctx.getResources().getDimensionPixelSize(R.dimen.issue_blocker_stroke));
        }

        ImageView iconView = card.findViewById(R.id.issueIcon);
        iconView.setImageResource(icon);
        ImageViewCompat.setImageTintList(iconView, ContextCompat.getColorStateList(ctx, ok ? border : text));

        TextView title = card.findViewById(R.id.issueTitle);
        title.setText(issue.title);
        title.setTextColor(ContextCompat.getColor(ctx, text));
        TextView body = card.findViewById(R.id.issueBody);
        body.setText(issue.body);
        body.setTextColor(ContextCompat.getColor(ctx, text));

        Button action = card.findViewById(R.id.issueAction);
        if (issue.action == ReadinessCheck.Action.NONE || issue.actionLabel == 0) {
            action.setVisibility(View.GONE);
        } else {
            action.setText(issue.actionLabel);
            action.setOnClickListener(v -> fix(ctx, issue.action));
        }
        return card;
    }

    private void fix(Context ctx, ReadinessCheck.Action action) {
        if (action == ReadinessCheck.Action.ALLOW_ROAMING) {
            Util.save(ctx, "pref_sms_roaming", true);
            notifyItemChanged(0);
        } else if (fixer != null) {
            fixer.fix(action);
        }
    }
}
