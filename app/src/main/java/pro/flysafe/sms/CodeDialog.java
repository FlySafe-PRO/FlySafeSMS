package pro.flysafe.sms;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import pro.flysafe.sms.util.Util;

/** Private code: lets anyone with the request line ask for this phone's location. */
final class CodeDialog {
    private CodeDialog() {
    }

    static void show(Context ctx, Runnable onChanged) {
        View root = LayoutInflater.from(ctx).inflate(R.layout.dialog_code, null, false);
        AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle(R.string.code_title)
                .setView(root)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        dialog.setOnDismissListener(d -> onChanged.run());

        root.findViewById(R.id.generate).setOnClickListener(v -> {
            if (!LocalCode.create(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
            bind(root);
        });
        root.findViewById(R.id.revoke).setOnClickListener(v -> new AlertDialog.Builder(ctx)
                .setTitle(R.string.code_revoke).setMessage(R.string.code_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.code_revoke, (d, which) -> {
                    if (!LocalCode.revoke(ctx)) Toast.makeText(ctx, R.string.code_error, Toast.LENGTH_LONG).show();
                    bind(root);
                }).show());
        root.findViewById(R.id.number).setOnClickListener(v -> invite(ctx, () -> bind(root)));
        root.findViewById(R.id.share).setOnClickListener(v -> {
            String code = LocalCode.read(ctx);
            if (code == null) return;
            Intent share = new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, SmsRequest.localMessage(code));
            launch(ctx, Intent.createChooser(share, ctx.getString(R.string.code_share)));
        });
        bind(root);
        dialog.show();
    }

    private static void bind(View root) {
        Context ctx = root.getContext();
        String code = LocalCode.read(ctx);
        root.findViewById(R.id.paused).setVisibility(Util.getBoolean(ctx, "pref_sms_loc", true) ? View.GONE : View.VISIBLE);
        root.findViewById(R.id.generate).setVisibility(code == null ? View.VISIBLE : View.GONE);
        root.findViewById(R.id.activeCode).setVisibility(code == null ? View.GONE : View.VISIBLE);
        ((TextView) root.findViewById(R.id.requestLine)).setText(code == null ? "" : SmsRequest.localMessage(code));
    }

    static void invite(Context ctx, Runnable onChanged) {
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
            onChanged.run();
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
