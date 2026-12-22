package pro.flysafe.sms;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Below the friends list: the private code entry and a link to the guide. */
final class FooterAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private final Runnable onChanged;

    FooterAdapter(Runnable onChanged) {
        this.onChanged = onChanged;
    }

    @Override public int getItemCount() { return 1; }

    @NonNull @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_footer, parent, false);
        return new RecyclerView.ViewHolder(view) {};
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        View root = holder.itemView;
        Context ctx = root.getContext();
        ((TextView) root.findViewById(R.id.codeState)).setText(
                LocalCode.read(ctx) == null ? R.string.code_row_off : R.string.code_row_on);
        root.findViewById(R.id.openCode).setOnClickListener(v -> CodeDialog.show(ctx, onChanged));
        root.findViewById(R.id.openHelp).setOnClickListener(v ->
                ctx.startActivity(new Intent(ctx, HelpActivity.class)));
    }
}
