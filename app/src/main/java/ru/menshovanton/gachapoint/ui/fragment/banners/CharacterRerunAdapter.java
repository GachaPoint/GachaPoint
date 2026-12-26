package ru.menshovanton.gachapoint.ui.fragment.banners;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.CharacterRerunInfo;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;

public class CharacterRerunAdapter extends RecyclerView.Adapter<CharacterRerunAdapter.RerunViewHolder> {

    public interface ItemIconResolver {
        @Nullable
        String resolveIconUrl(@Nullable GameType gameType, @NonNull String itemName);
    }

    private enum RerunTier {
        NEVER,
        ACTIVE,
        LONG_AGO,
        RECENT,
        NORMAL
    }

    private static final class RerunUiModel {
        final CharacterRerunInfo rerun;
        final String name;
        final GameType gameType;
        final int days;
        @Nullable
        final String lastVersion;
        final RerunTier tier;

        RerunUiModel(@NonNull CharacterRerunInfo rerun, boolean isRussian) {
            this.rerun = rerun;
            this.name = isRussian
                    ? (!rerun.getCharacterNameRu().isEmpty() ? rerun.getCharacterNameRu() : rerun.getCharacterNameEn())
                    : (!rerun.getCharacterNameEn().isEmpty() ? rerun.getCharacterNameEn() : rerun.getCharacterNameRu());
            this.gameType = GameType.fromId(rerun.getGameType());
            this.days = rerun.getDaysSinceLastRerun();
            this.lastVersion = rerun.getLastVersion();

            if (this.days == 999 || this.lastVersion == null) {
                this.tier = RerunTier.NEVER;
            } else if (this.days <= 0) {
                this.tier = RerunTier.ACTIVE;
            } else if (this.days > 180) {
                this.tier = RerunTier.LONG_AGO;
            } else if (this.days < 60) {
                this.tier = RerunTier.RECENT;
            } else {
                this.tier = RerunTier.NORMAL;
            }
        }
    }

    private final List<RerunUiModel> items = new ArrayList<>();
    @Nullable
    private ItemIconResolver iconResolver;

    public void setIconResolver(@Nullable ItemIconResolver iconResolver) {
        this.iconResolver = iconResolver;
    }

    public void submitList(List<CharacterRerunInfo> newItems) {
        List<RerunUiModel> nextModels = new ArrayList<>();
        if (newItems != null) {
            boolean isRussian = "ru".equalsIgnoreCase(Locale.getDefault().getLanguage());
            for (CharacterRerunInfo item : newItems) {
                if (item != null) {
                    nextModels.add(new RerunUiModel(item, isRussian));
                }
            }
        }

        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
            @Override
            public int getOldListSize() {
                return items.size();
            }

            @Override
            public int getNewListSize() {
                return nextModels.size();
            }

            @Override
            public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                RerunUiModel oldModel = items.get(oldItemPosition);
                RerunUiModel newModel = nextModels.get(newItemPosition);
                return oldModel.gameType == newModel.gameType
                        && Objects.equals(oldModel.rerun.getCharacterNameRu(), newModel.rerun.getCharacterNameRu())
                        && Objects.equals(oldModel.rerun.getCharacterNameEn(), newModel.rerun.getCharacterNameEn());
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                RerunUiModel oldModel = items.get(oldItemPosition);
                RerunUiModel newModel = nextModels.get(newItemPosition);
                return oldModel.days == newModel.days
                        && oldModel.tier == newModel.tier
                        && Objects.equals(oldModel.name, newModel.name)
                        && Objects.equals(oldModel.lastVersion, newModel.lastVersion);
            }
        });

        items.clear();
        items.addAll(nextModels);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public RerunViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_character_rerun, parent, false);
        return new RerunViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RerunViewHolder holder, int position) {
        RerunUiModel model = items.get(position);
        Context context = holder.itemView.getContext();

        String name = model.name;
        holder.tvName.setText(name);
        String iconUrl = iconResolver != null ? iconResolver.resolveIconUrl(model.gameType, name) : null;

        AvatarImageLoader.loadAvatar(
                context,
                iconUrl,
                name,
                holder.ivAvatar,
                holder.tvAvatarLetter
        );

        if (model.tier == RerunTier.NEVER) {
            holder.tvLastSeen.setText(context.getString(R.string.banners_rerun_never));
            holder.tvDaysBadge.setText("—");
            holder.cardDaysBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pull_pity_badge_bg)));
            holder.tvDaysBadge.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
        } else if (model.tier == RerunTier.ACTIVE) {
            holder.tvLastSeen.setText(context.getString(R.string.banners_last_seen, "v" + model.lastVersion));
            holder.tvDaysBadge.setText(context.getString(R.string.banners_rerun_active));
            holder.cardDaysBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_green_bg)));
            holder.tvDaysBadge.setTextColor(ContextCompat.getColor(context, R.color.checked));
        } else {
            holder.tvLastSeen.setText(context.getString(R.string.banners_last_seen, "v" + model.lastVersion));
            holder.tvDaysBadge.setText(context.getString(R.string.banners_rerun_days_ago, model.days));

            if (model.tier == RerunTier.LONG_AGO) {
                holder.cardDaysBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_red_bg)));
                holder.tvDaysBadge.setTextColor(ContextCompat.getColor(context, R.color.missed));
            } else if (model.tier == RerunTier.RECENT) {
                holder.cardDaysBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_green_bg)));
                holder.tvDaysBadge.setTextColor(ContextCompat.getColor(context, R.color.checked));
            } else {
                holder.cardDaysBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pull_pity_badge_bg)));
                holder.tvDaysBadge.setTextColor(ContextCompat.getColor(context, R.color.text));
            }
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class RerunViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivAvatar;
        final TextView tvAvatarLetter;
        final TextView tvName;
        final TextView tvLastSeen;
        final MaterialCardView cardDaysBadge;
        final TextView tvDaysBadge;

        RerunViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.iv_rerun_avatar);
            tvAvatarLetter = itemView.findViewById(R.id.tv_rerun_avatar_letter);
            tvName = itemView.findViewById(R.id.tv_rerun_character_name);
            tvLastSeen = itemView.findViewById(R.id.tv_rerun_last_seen);
            cardDaysBadge = itemView.findViewById(R.id.card_rerun_badge);
            tvDaysBadge = itemView.findViewById(R.id.tv_rerun_days_badge);
        }
    }
}
