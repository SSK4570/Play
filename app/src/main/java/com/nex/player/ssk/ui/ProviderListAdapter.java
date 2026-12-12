package com.nex.player.ssk.ui;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nex.player.ssk.R;
import com.nex.player.ssk.utils.Provider;
import com.nex.player.ssk.utils.ThemeManager;

import java.util.List;

/** Playlist list where any number of playlists can be switched on at the same time. */
public class ProviderListAdapter extends RecyclerView.Adapter<ProviderListAdapter.VH> {

    public interface OnProviderClick  { void onClick(Provider p); }
    public interface OnProviderMore   { void onMore(Provider p); }

    private final List<Provider> items;
    private final List<Long> activeIds;
    private final ThemeManager.Palette palette;
    private final OnProviderClick onToggle;
    private final OnProviderMore  onMore;

    public ProviderListAdapter(List<Provider> items, List<Long> activeIds, ThemeManager.Palette palette,
                               OnProviderClick onToggle, OnProviderMore onMore) {
        this.items     = items;
        this.activeIds = activeIds;
        this.palette   = palette;
        this.onToggle  = onToggle;
        this.onMore    = onMore;
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_provider, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        Provider p     = items.get(pos);
        boolean active = activeIds.contains(p.getId());
        float density  = h.itemView.getResources().getDisplayMetrics().density;

        String nm = p.getName();
        h.tvName.setText(nm == null || nm.isEmpty() ? String.valueOf(p.getDisplayUrl()) : nm);
        // Provider text follows the app theme: active playlists use the accent colour.
        h.tvName.setTextColor(active ? palette.accent : Color.WHITE);
        h.tvUrl.setTextColor(palette.muted);
        String url = p.getDisplayUrl();
        if (url != null && !url.isEmpty()) { h.tvUrl.setText(url); h.tvUrl.setVisibility(View.VISIBLE); }
        else h.tvUrl.setVisibility(View.GONE);

        h.cbActive.setChecked(active);
        h.cbActive.setButtonTintList(ColorStateList.valueOf(active ? palette.accent : palette.muted));
        h.btnMore.setImageTintList(ColorStateList.valueOf(palette.muted));

        // Active row is highlighted in the theme colour; focus (TV remote) gets the themed outline.
        int fill = active ? androidx.core.graphics.ColorUtils.blendARGB(palette.card, palette.accent, 0.16f)
                          : palette.card;
        h.itemView.setBackground(ThemeManager.focusCard(fill, palette.accent, 0, density));
        h.itemView.setOnClickListener(v -> onToggle.onClick(p));
        h.btnMore.setOnClickListener(v -> onMore.onMore(p));
    }

    @Override public int getItemCount() { return items == null ? 0 : items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        CheckBox cbActive;
        TextView tvName, tvUrl;
        ImageButton btnMore;
        VH(View v) {
            super(v);
            cbActive = v.findViewById(R.id.rbActive);
            tvName   = v.findViewById(R.id.tvProviderName);
            tvUrl    = v.findViewById(R.id.tvProviderUrl);
            btnMore  = v.findViewById(R.id.btnProviderMore);
        }
    }
}
