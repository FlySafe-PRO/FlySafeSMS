package pro.flysafe.sms;

import android.content.Context;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import pro.flysafe.sms.util.Util;

// Only accessed on the main thread by the settings screen, receiver and reply service.
final class LocalCode {
    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getNoBackupFilesDir(), "sms-request"));
    }

    static String read(Context context) {
        String owner = Util.getUID(context);
        if (Util.isEmpty(owner)) return null;
        try {
            String saved = new String(file(context).readFully(), StandardCharsets.UTF_8);
            int separator = saved.indexOf('\n');
            if (separator > 0 && saved.substring(0, separator).equals(owner)) {
                String code = saved.substring(separator + 1);
                if (code.matches("[a-f0-9]{32}")) return code;
            }
        } catch (IOException ignored) {
            // Missing or unreadable codes never authorize a request.
        }
        return null;
    }

    static boolean create(Context context) {
        String owner = Util.getUID(context);
        if (Util.isEmpty(owner)) return false;
        String code = SmsRequest.generateCode();
        AtomicFile file = file(context);
        FileOutputStream out = null;
        try {
            out = file.startWrite();
            out.write((owner + "\n" + code).getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out);
            return code.equals(read(context));
        } catch (IOException e) {
            if (out != null) file.failWrite(out);
            return false;
        }
    }

    static boolean revoke(Context context) {
        AtomicFile file = file(context);
        file.delete();
        return !file.getBaseFile().exists() && read(context) == null;
    }
}
