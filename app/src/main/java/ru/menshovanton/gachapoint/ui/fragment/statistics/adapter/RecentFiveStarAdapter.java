package ru.menshovanton.gachapoint.ui.fragment.statistics.adapter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.BannerType;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.FiveStarDropItem;

public class RecentFiveStarAdapter extends RecyclerView.Adapter<RecentFiveStarAdapter.ViewHolder> {

    private final List<FiveStarDropItem> items = new ArrayList<>();
    private GameType gameType = GameType.GENSHIN;
    private boolean showBannerName = true;
    private final DateTimeFormatter displayFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    @SuppressLint("NotifyDataSetChanged")
    public void setData(List<FiveStarDropItem> newItems, GameType gameType, boolean showBannerName) {
        this.items.clear();
        if (newItems != null) {
            this.items.addAll(newItems);
        }
        this.gameType = gameType != null ? gameType : GameType.GENSHIN;
        this.showBannerName = showBannerName;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_recent_five_star, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FiveStarDropItem item = items.get(position);
        Context context = holder.itemView.getContext();

        CatalogItem catalogItem = item.getCatalogItem();
        String displayName = (catalogItem != null && !catalogItem.getName(context).isEmpty())
                ? catalogItem.getName(context)
                : item.getName();
        holder.tvDropName.setText(displayName);

        String iconUrl = catalogItem != null ? catalogItem.getIconUrl() : null;
        AvatarImageLoader.loadAvatar(context, iconUrl, displayName, holder.ivDropAvatar, holder.tvDropAvatarLetter);

        String dateStr = formatDate(item.getDateTime());
        if (showBannerName) {
            String bannerLabel = getShortBannerLabel(context, item.getBannerType());
            holder.tvDropMeta.setText(dateStr.isEmpty() ? bannerLabel : bannerLabel + " · " + dateStr);
        } else {
            holder.tvDropMeta.setText(dateStr);
        }

        BannerInfo bannerInfo = gameType.getBannerInfo(item.getBannerType());
        boolean hasFiftyFifty = bannerInfo != null && bannerInfo.hasFiftyFifty();
        PityStatus status = item.getPityStatus();
        if (hasFiftyFifty && status != null && status != PityStatus.NONE) {
            holder.cardDropStatus.setVisibility(View.VISIBLE);
            if (status == PityStatus.WIN_50_50) {
                holder.tvDropStatus.setText(R.string.stat_status_win_5050);
                holder.tvDropStatus.setTextColor(ContextCompat.getColor(context, R.color.checked));
                holder.cardDropStatus.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_green_bg));
            } else if (status == PityStatus.LOSS_50_50) {
                holder.tvDropStatus.setText(R.string.stat_status_loss_5050);
                holder.tvDropStatus.setTextColor(ContextCompat.getColor(context, R.color.missed));
                holder.cardDropStatus.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_red_bg));
            } else {
                holder.tvDropStatus.setText(R.string.stat_status_guaranteed);
                holder.tvDropStatus.setTextColor(ContextCompat.getColor(context, R.color.check));
                holder.cardDropStatus.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_blue_bg));
            }
        } else {
            holder.cardDropStatus.setVisibility(View.GONE);
        }

        holder.tvDropPity.setText(String.format(Locale.getDefault(), "%d", item.getPity()));
        if (item.getPityTier() == FiveStarDropItem.PityTier.EARLY) {
            holder.tvDropPity.setTextColor(ContextCompat.getColor(context, R.color.checked));
            holder.cardDropPity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_green_bg));
        } else if (item.getPityTier() == FiveStarDropItem.PityTier.LATE) {
            holder.tvDropPity.setTextColor(ContextCompat.getColor(context, R.color.missed));
            holder.cardDropPity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_red_bg));
        } else {
            holder.tvDropPity.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            holder.cardDropPity.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_gold_bg));
        }
    }

    public static String getShortBannerLabel(Context context, String dbKey) {
        if (dbKey == null) return context.getString(R.string.stat_banner_short_event);
        if (BannerType.EVENT.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_event);
        if (BannerType.STANDARD.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_standard);
        if (BannerType.WEAPON.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_weapon);
        if (BannerType.CHRONICLE.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_chronicle);
        if (BannerType.BEGINNER.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_beginner);
        if (BannerType.BANGBOO.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_bangboo);
        if (BannerType.SPECIAL.getDbKey().equals(dbKey)) return context.getString(R.string.stat_banner_short_special);
        return context.getString(R.string.stat_banner_short_event);
    }

    private String formatDate(String rawDate) {
        if (rawDate == null || rawDate.trim().length() < 10) return "";
        try {
            return LocalDate.parse(rawDate.trim().substring(0, 10)).format(displayFormatter);
        } catch (Exception ignored) {
            return rawDate.trim();
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        final ImageView ivDropAvatar;
        final TextView tvDropAvatarLetter;
        final TextView tvDropName;
        final TextView tvDropMeta;
        final MaterialCardView cardDropStatus;
        final TextView tvDropStatus;
        final MaterialCardView cardDropPity;
        final TextView tvDropPity;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivDropAvatar = itemView.findViewById(R.id.iv_drop_avatar);
            tvDropAvatarLetter = itemView.findViewById(R.id.tv_drop_avatar_letter);
            tvDropName = itemView.findViewById(R.id.tv_drop_name);
            tvDropMeta = itemView.findViewById(R.id.tv_drop_meta);
            cardDropStatus = itemView.findViewById(R.id.card_drop_status);
            tvDropStatus = itemView.findViewById(R.id.tv_drop_status);
            cardDropPity = itemView.findViewById(R.id.card_drop_pity);
            tvDropPity = itemView.findViewById(R.id.tv_drop_pity);
        }
    }
}
