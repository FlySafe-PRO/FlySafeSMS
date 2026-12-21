package pro.flysafe.sms;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;

import pro.flysafe.sms.util.Util;

final class SetupAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final View.OnClickListener addFriend;

    SetupAdapter(View.OnClickListener addFriend) {
        this.addFriend = addFriend;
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
        });
        roaming.setOnCheckedChangeListener((button, checked) -> Util.save(ctx, "pref_sms_roaming", checked));
        root.findViewById(R.id.generate).setOnClickListener(v -> {
            if (!LocalCode.create(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
            showCode(root);
        });
        root.findViewById(R.id.revoke).setOnClickListener(v -> new AlertDialog.Builder(ctx)
                .setTitle(R.string.code_revoke).setMessage(R.string.code_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.code_revoke, (dialog, which) -> {
                    if (!LocalCode.revoke(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
                    showCode(root);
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
