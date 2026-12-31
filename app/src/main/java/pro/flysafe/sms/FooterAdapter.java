package pro.flysafe.sms;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Below the friends list: a link to the guide. */
final class FooterAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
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
        root.findViewById(R.id.openHelp).setOnClickListener(v ->
                ctx.startActivity(new Intent(ctx, HelpActivity.class)));
    }
}
