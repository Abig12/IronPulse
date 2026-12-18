package com.ironpulse.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.ironpulse.app.R;
import com.ironpulse.app.logic.Leaderboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class LeaderboardAdapter extends RecyclerView.Adapter<LeaderboardAdapter.ViewHolder> {
    private final List<Leaderboard.Entry> items = new ArrayList<>();

    public void submit(List<Leaderboard.Entry> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_leaderboard, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Leaderboard.Entry entry = items.get(position);
        holder.tvRank.setText(String.valueOf(entry.rank));
        if (entry.rank == 1) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_gold);
            holder.tvRank.setTextColor(holder.itemView.getContext().getColor(R.color.accent_ink));
        } else if (entry.rank == 2) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_silver);
            holder.tvRank.setTextColor(holder.itemView.getContext().getColor(R.color.accent_ink));
        } else if (entry.rank == 3) {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_bronze);
            holder.tvRank.setTextColor(holder.itemView.getContext().getColor(R.color.accent_ink));
        } else {
            holder.tvRank.setBackgroundResource(R.drawable.bg_rank_default);
            holder.tvRank.setTextColor(holder.itemView.getContext().getColor(R.color.text));
        }
        holder.tvName.setText(entry.name);
        holder.tvTitle.setText(entry.title);
        holder.tvReps.setText(UiUtils.number(entry.reps));
        holder.tvYou.setVisibility(entry.isUser ? View.VISIBLE : View.GONE);
        holder.itemView.setBackgroundResource(entry.isUser
                ? R.drawable.bg_leaderboard_user : R.drawable.bg_leaderboard_row);
        holder.itemView.setContentDescription(String.format(Locale.US,
                "Rank %d, %s, %d reps, title %s%s", entry.rank, entry.name, entry.reps,
                entry.title, entry.isUser ? ", you" : ""));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvRank;
        final TextView tvName;
        final TextView tvYou;
        final TextView tvTitle;
        final TextView tvReps;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvRank = itemView.findViewById(R.id.tv_rank);
            tvName = itemView.findViewById(R.id.tv_name);
            tvYou = itemView.findViewById(R.id.tv_you);
            tvTitle = itemView.findViewById(R.id.tv_title);
            tvReps = itemView.findViewById(R.id.tv_reps);
        }
    }
}
