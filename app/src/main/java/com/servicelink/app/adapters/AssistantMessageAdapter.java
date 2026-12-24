package com.servicelink.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.servicelink.app.R;
import com.servicelink.app.models.AssistantMessage;
import com.servicelink.app.models.ServiceRecommendation;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for the conversational service assistant thread.
 */
public class AssistantMessageAdapter
        extends RecyclerView.Adapter<AssistantMessageAdapter.MessageViewHolder> {

    public interface AssistantListener {
        void onRecommendationClick(ServiceRecommendation recommendation);

        void onSuggestionClick(String suggestion);
    }

    private final List<AssistantMessage> messages = new ArrayList<>();
    private final AssistantListener listener;

    public AssistantMessageAdapter(List<AssistantMessage> initialMessages, AssistantListener listener) {
        if (initialMessages != null) {
            messages.addAll(initialMessages);
        }
        this.listener = listener;
    }

    public void addMessage(AssistantMessage message) {
        if (message == null) {
            return;
        }
        messages.add(message);
        notifyItemInserted(messages.size() - 1);
    }

    public void replaceMessages(List<AssistantMessage> newMessages) {
        messages.clear();
        if (newMessages != null) {
            messages.addAll(newMessages);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_assistant_message, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        AssistantMessage item = messages.get(position);
        if (item.getType() == AssistantMessage.TYPE_USER) {
            holder.cardUser.setVisibility(View.VISIBLE);
            holder.layoutAssistant.setVisibility(View.GONE);
            holder.tvUser.setText(item.getText());
            return;
        }

        holder.cardUser.setVisibility(View.GONE);
        holder.layoutAssistant.setVisibility(View.VISIBLE);
        holder.tvAssistant.setText(item.getText());

        List<ServiceRecommendation> recs = item.getRecommendations();
        if (recs != null && !recs.isEmpty()) {
            holder.rvRecommendations.setVisibility(View.VISIBLE);
            if (holder.rvRecommendations.getLayoutManager() == null) {
                holder.rvRecommendations.setLayoutManager(
                        new LinearLayoutManager(holder.itemView.getContext(), LinearLayoutManager.HORIZONTAL, false));
            }
            ServiceRecommendationAdapter recAdapter = new ServiceRecommendationAdapter(
                    recs,
                    rec -> {
                        if (listener != null) {
                            listener.onRecommendationClick(rec);
                        }
                    }
            );
            holder.rvRecommendations.setAdapter(recAdapter);
        } else {
            holder.rvRecommendations.setVisibility(View.GONE);
            holder.rvRecommendations.setAdapter(null);
        }

        List<String> suggestions = item.getSuggestions();
        holder.chipGroupSuggestions.removeAllViews();
        if (suggestions != null && !suggestions.isEmpty()) {
            holder.chipGroupSuggestions.setVisibility(View.VISIBLE);
            for (String suggestion : suggestions) {
                Chip chip = new Chip(holder.itemView.getContext());
                chip.setText(suggestion);
                chip.setClickable(true);
                chip.setCheckable(false);
                chip.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onSuggestionClick(suggestion);
                    }
                });
                holder.chipGroupSuggestions.addView(chip);
            }
        } else {
            holder.chipGroupSuggestions.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class MessageViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardUser;
        final TextView tvUser;
        final LinearLayout layoutAssistant;
        final TextView tvAssistant;
        final RecyclerView rvRecommendations;
        final ChipGroup chipGroupSuggestions;

        MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            cardUser = itemView.findViewById(R.id.cardUserMessage);
            tvUser = itemView.findViewById(R.id.tvUserMessage);
            layoutAssistant = itemView.findViewById(R.id.layoutAssistantMessage);
            tvAssistant = itemView.findViewById(R.id.tvAssistantMessage);
            rvRecommendations = itemView.findViewById(R.id.rvAssistantRecommendations);
            chipGroupSuggestions = itemView.findViewById(R.id.chipGroupAssistantSuggestions);
        }
    }
}
