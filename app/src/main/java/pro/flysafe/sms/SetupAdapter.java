package pro.flysafe.sms;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.List;

import pro.flysafe.sms.util.Util;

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
        root.findViewById(R.id.addFriend).setOnClickListener(addFriend);
        root.findViewById(R.id.openHelp).setOnClickListener(v ->
                ctx.startActivity(new Intent(ctx, HelpActivity.class)));
        root.findViewById(R.id.noFriends).setVisibility(hasFriends ? View.GONE : View.VISIBLE);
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
            showCode(root);
            showStatus(root);
        });
        roaming.setOnCheckedChangeListener((button, checked) -> {
            Util.save(ctx, "pref_sms_roaming", checked);
            showStatus(root);
        });
        root.findViewById(R.id.generate).setOnClickListener(v -> {
            if (!LocalCode.create(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
            showCode(root);
            showStatus(root);
        });
        root.findViewById(R.id.revoke).setOnClickListener(v -> new AlertDialog.Builder(ctx)
                .setTitle(R.string.code_revoke).setMessage(R.string.code_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.code_revoke, (dialog, which) -> {
                    if (!LocalCode.revoke(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
                    showCode(root);
                    showStatus(root);
                }).show());
        root.findViewById(R.id.number).setOnClickListener(v -> invite(ctx));
        root.findViewById(R.id.share).setOnClickListener(v -> {
            String code = LocalCode.read(ctx);
            if (code == null) return;
            Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, SmsRequest.localMessage(code));
            launch(ctx, Intent.createChooser(share, ctx.getString(R.string.code_share)));
        });
        showCode(root);
        showStatus(root);
    }

    private void showStatus(View root) {
        Context ctx = root.getContext();
        List<ReadinessCheck.Issue> issues = ReadinessCheck.check(ctx, friendCanRequest);
        boolean blocked = ReadinessCheck.hasBlocker(issues);

        TextView headline = root.findViewById(R.id.statusHeadline);
        headline.setText(blocked ? R.string.status_not_ready : R.string.status_ready);
        headline.setTextColor(ContextCompat.getColor(ctx, blocked ? R.color.sms_warning_text : R.color.sms_ok_text));

        LinearLayout container = root.findViewById(R.id.issues);
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(ctx);
        if (blocked) {
            TextView hint = (TextView) inflater.inflate(R.layout.row_issue_hint, container, false);
            container.addView(hint);
        } else {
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
        if (action == ReadinessCheck.Action.TURN_ON_REPLIES) {
            Util.save(ctx, "pref_sms_loc", true);
            notifyItemChanged(0);
        } else if (action == ReadinessCheck.Action.ALLOW_ROAMING) {
            Util.save(ctx, "pref_sms_roaming", true);
            notifyItemChanged(0);
        } else if (fixer != null) {
            fixer.fix(action);
        }
    }

    private void showCode(View root) {
        String code = LocalCode.read(root.getContext());
        boolean enabled = ((SwitchMaterial) root.findViewById(R.id.smsEnabledSwitch)).isChecked();
        root.findViewById(R.id.paused).setVisibility(enabled ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.generate).setVisibility(code == null ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.activeCode).setVisibility(code == null ? View.GONE : View.VISIBLE);
        TextView line = root.findViewById(R.id.requestLine);
        line.setText(code == null ? "" : SmsRequest.localMessage(code));
    }

    void invite(Context ctx) {
        EditText phone = new EditText(ctx);
        phone.setInputType(InputType.TYPE_CLASS_PHONE);
        phone.setHint(R.string.sms_enter_phone_hint);
        boolean create = LocalCode.read(ctx) == null;
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.code_number)
                .setMessage(ctx.getString(R.string.code_body) + "\n\n" + ctx.getString(R.string.code_warning))
                .setView(phone)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(create ? R.string.code_create : R.string.code_compose, null)
                .show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String number = phone.getText().toString().replaceAll("[ ()-]", "");
            if (!number.matches("[+]?[0-9]{5,15}")) {
                phone.setError(ctx.getString(R.string.sms_enter_phone_invalid));
                return;
            }
            if (create && LocalCode.read(ctx) == null && !LocalCode.create(ctx)) {
                Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
                return;
            }
            String code = LocalCode.read(ctx);
            if (code == null) return;
            notifyItemChanged(0);
            dialog.dismiss();
            Intent sms = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + number));
            sms.putExtra("sms_body", ctx.getString(R.string.code_invite, SmsRequest.localMessage(code)));
            launch(ctx, sms);
        });
    }

    private static void launch(Context ctx, Intent intent) {
        try {
            ctx.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(ctx, R.string.code_no_app, Toast.LENGTH_LONG).show();
        }
    }
}
