package ru.menshovanton.gachapoint.ui.fragment.banners;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerScheduleItem;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;

public class BannersScheduleAdapter extends RecyclerView.Adapter<BannersScheduleAdapter.BannerViewHolder> {

    public interface ItemIconResolver {
        @Nullable
        String resolveIconUrl(@Nullable GameType gameType, @NonNull String itemName);
    }

    private static final DateTimeFormatter ISO_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;

    private enum BannerStatusKind {
        CURRENT,
        ANNOUNCED,
        PAST,
        UNKNOWN
    }

    private static final class BannerUiModel {
        final BannerScheduleItem banner;
        final String id;
        final GameType gameType;
        final String cleanVersion;
        final List<String> fiveStars;
        final String fiveStarsText;
        final List<String> fourStars;
        final String fourStarsText;
        final boolean hasFourStars;
        final String datesText;
        final BannerStatusKind statusKind;
        final long timerDays;

        BannerUiModel(@NonNull BannerScheduleItem banner, @NonNull LocalDate today, boolean isRussian) {
            this.banner = banner;
            this.id = banner.getId();
            this.gameType = GameType.fromId(banner.getGameType());
            this.cleanVersion = banner.getVersion().replaceAll("^[vV]+", "");
            this.fiveStars = isRussian && !banner.getFeaturedFiveStarsRu().isEmpty()
                    ? banner.getFeaturedFiveStarsRu()
                    : (!isRussian && !banner.getFeaturedFiveStarsEn().isEmpty()
                    ? banner.getFeaturedFiveStarsEn()
                    : banner.getFeaturedFiveStars());
            String joinedFive = TextUtils.join(", ", this.fiveStars);
            this.fiveStarsText = !joinedFive.isEmpty() ? joinedFive : "—";

            this.fourStars = isRussian && !banner.getFeaturedFourStarsRu().isEmpty()
                    ? banner.getFeaturedFourStarsRu()
                    : (!isRussian && !banner.getFeaturedFourStarsEn().isEmpty()
                    ? banner.getFeaturedFourStarsEn()
                    : banner.getFeaturedFourStars());
            this.hasFourStars = !this.fourStars.isEmpty();
            this.fourStarsText = this.hasFourStars ? TextUtils.join(", ", this.fourStars) : "";
            this.datesText = banner.getStartDate() + " — " + banner.getEndDate();

            BannerStatusKind parsedKind = BannerStatusKind.UNKNOWN;
            long parsedDays = -1L;
            try {
                LocalDate start = LocalDate.parse(banner.getStartDate(), ISO_FORMATTER);
                LocalDate end = LocalDate.parse(banner.getEndDate(), ISO_FORMATTER);
                String bannerStatus = banner.getStatus();
                boolean isCurrent = "CURRENT".equalsIgnoreCase(bannerStatus) || (!today.isBefore(start) && !today.isAfter(end));
                boolean isAnnounced = !isCurrent && ("ANNOUNCED".equalsIgnoreCase(bannerStatus) || today.isBefore(start));
                if (isCurrent) {
                    parsedKind = BannerStatusKind.CURRENT;
                    parsedDays = ChronoUnit.DAYS.between(today, end);
                } else if (isAnnounced) {
                    parsedKind = BannerStatusKind.ANNOUNCED;
                    parsedDays = ChronoUnit.DAYS.between(today, start);
                } else {
                    parsedKind = BannerStatusKind.PAST;
                }
            } catch (Exception ignored) {
            }
            this.statusKind = parsedKind;
            this.timerDays = parsedDays;
        }
    }

    private static final class AvatarSlot {
        final MaterialCardView card;
        final TextView tvLetter;
        final ImageView ivAvatar;

        AvatarSlot(MaterialCardView card, TextView tvLetter, ImageView ivAvatar) {
            this.card = card;
            this.tvLetter = tvLetter;
            this.ivAvatar = ivAvatar;
        }
    }

    private final List<BannerUiModel> items = new ArrayList<>();
    @Nullable
    private ItemIconResolver iconResolver;

    public void setIconResolver(@Nullable ItemIconResolver iconResolver) {
        this.iconResolver = iconResolver;
    }

    public void submitList(List<BannerScheduleItem> newItems) {
        List<BannerUiModel> nextModels = new ArrayList<>();
        if (newItems != null) {
            LocalDate today = LocalDate.now();
            boolean isRussian = "ru".equalsIgnoreCase(Locale.getDefault().getLanguage());
            for (BannerScheduleItem item : newItems) {
                if (item != null) {
                    nextModels.add(new BannerUiModel(item, today, isRussian));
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
                return Objects.equals(items.get(oldItemPosition).id, nextModels.get(newItemPosition).id);
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                BannerUiModel oldModel = items.get(oldItemPosition);
                BannerUiModel newModel = nextModels.get(newItemPosition);
                return oldModel.gameType == newModel.gameType
                        && oldModel.banner.getPhase() == newModel.banner.getPhase()
                        && oldModel.statusKind == newModel.statusKind
                        && oldModel.timerDays == newModel.timerDays
                        && Objects.equals(oldModel.cleanVersion, newModel.cleanVersion)
                        && Objects.equals(oldModel.datesText, newModel.datesText)
                        && Objects.equals(oldModel.banner.getType(), newModel.banner.getType())
                        && Objects.equals(oldModel.fiveStars, newModel.fiveStars)
                        && Objects.equals(oldModel.fourStars, newModel.fourStars);
            }
        });

        items.clear();
        items.addAll(nextModels);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public BannerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_banner_schedule, parent, false);
        return new BannerViewHolder(view);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull BannerViewHolder holder, int position) {
        BannerUiModel model = items.get(position);
        BannerScheduleItem banner = model.banner;
        Context context = holder.itemView.getContext();

        GameType gameType = model.gameType;
        String cleanVersion = model.cleanVersion;
        String weaponTypeLabel = getWeaponTypeLabel(gameType, context);
        String characterTypeLabel = getCharacterTypeLabel(gameType, context);

        if (banner.isChronicled()) {
            int chronicledRes = gameType == GameType.HSR
                    ? R.string.banner_type_hsr_chronicled
                    : R.string.banner_type_genshin_chronicled;
            holder.tvVersionTitle.setText(cleanVersion + " — " + context.getString(chronicledRes));
        } else if (banner.isCollab()) {
            holder.tvVersionTitle.setText(cleanVersion + " — " + context.getString(R.string.banner_type_collab));
        } else if (banner.isWeapon()) {
            holder.tvVersionTitle.setText(context.getString(R.string.banners_version_phase_format, cleanVersion, banner.getPhase())
                    + " • " + weaponTypeLabel);
        } else {
            holder.tvVersionTitle.setText(context.getString(R.string.banners_version_phase_format, cleanVersion, banner.getPhase()));
        }

        String itemTypeLabel = banner.isWeapon() ? weaponTypeLabel : characterTypeLabel;
        holder.tvFiveStarsLabel.setText(RareType.LEGENDARY.getDisplayRank(gameType, context) + " " + itemTypeLabel);
        holder.tvFourStarsLabel.setText(RareType.EPIC.getDisplayRank(gameType, context) + " " + itemTypeLabel);

        holder.tvFiveStars.setText(model.fiveStarsText);

        int fourStarsVisibility = model.hasFourStars ? View.VISIBLE : View.GONE;
        holder.tvFourStarsLabel.setVisibility(fourStarsVisibility);
        holder.tvFourStars.setVisibility(fourStarsVisibility);
        holder.llFourStarsAvatars.setVisibility(fourStarsVisibility);
        if (model.hasFourStars) {
            holder.tvFourStars.setText(model.fourStarsText);
        }

        holder.tvDates.setText(model.datesText);

        bindAvatars(holder.llFiveStarsAvatars, holder.fiveStarSlots, model.fiveStars, gameType, true, context);
        if (model.hasFourStars) {
            bindAvatars(holder.llFourStarsAvatars, holder.fourStarSlots, model.fourStars, gameType, false, context);
        } else {
            hideAvatars(holder.fourStarSlots);
        }

        if (model.statusKind == BannerStatusKind.CURRENT) {
            holder.tvStatus.setText(R.string.banners_status_current);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.checked));
            holder.cardStatus.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_green_bg)));

            if (model.timerDays >= 0) {
                holder.tvTimer.setText(context.getString(R.string.banners_days_left, (int) model.timerDays));
                holder.tvTimer.setTextColor(ContextCompat.getColor(context, R.color.checked));
                holder.tvTimer.setVisibility(View.VISIBLE);
            } else {
                holder.tvTimer.setVisibility(View.GONE);
            }
        } else if (model.statusKind == BannerStatusKind.ANNOUNCED) {
            holder.tvStatus.setText(R.string.banners_status_future);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
            holder.cardStatus.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_purple_bg)));

            if (model.timerDays > 0) {
                holder.tvTimer.setText(context.getString(R.string.banners_starts_in, (int) model.timerDays));
                holder.tvTimer.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
                holder.tvTimer.setVisibility(View.VISIBLE);
            } else {
                holder.tvTimer.setVisibility(View.GONE);
            }
        } else if (model.statusKind == BannerStatusKind.PAST) {
            holder.tvStatus.setText(R.string.banners_status_past);
            holder.tvStatus.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            holder.cardStatus.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pull_pity_badge_bg)));
            holder.tvTimer.setVisibility(View.GONE);
        } else {
            holder.tvTimer.setVisibility(View.GONE);
        }
    }

    private void hideAvatars(@NonNull List<AvatarSlot> pool) {
        for (int i = 0; i < pool.size(); i++) {
            pool.get(i).card.setVisibility(View.GONE);
        }
    }

    private void bindAvatars(
            LinearLayout container,
            List<AvatarSlot> pool,
            List<String> names,
            GameType gameType,
            boolean isFiveStar,
            Context context
    ) {
        if (container == null) return;
        if (names == null || names.isEmpty()) {
            container.setVisibility(View.GONE);
            hideAvatars(pool);
            return;
        }

        container.setVisibility(View.VISIBLE);
        int strokeColor = isFiveStar
                ? ContextCompat.getColor(context, R.color.rare_legendary)
                : ContextCompat.getColor(context, R.color.rare_epic);
        int bgColor = isFiveStar
                ? ContextCompat.getColor(context, R.color.badge_gold_bg)
                : ContextCompat.getColor(context, R.color.badge_purple_bg);

        while (pool.size() < names.size()) {
            AvatarSlot slot = createAvatarSlot(context);
            pool.add(slot);
            container.addView(slot.card);
        }

        for (int i = 0; i < pool.size(); i++) {
            AvatarSlot slot = pool.get(i);
            if (i < names.size()) {
                String name = names.get(i);
                String iconUrl = iconResolver != null ? iconResolver.resolveIconUrl(gameType, name) : null;
                slot.card.setVisibility(View.VISIBLE);
                slot.card.setStrokeColor(ColorStateList.valueOf(strokeColor));
                slot.card.setCardBackgroundColor(ColorStateList.valueOf(bgColor));
                slot.tvLetter.setTextColor(strokeColor);
                AvatarImageLoader.loadAvatar(context, iconUrl, name, slot.ivAvatar, slot.tvLetter);
            } else {
                slot.card.setVisibility(View.GONE);
            }
        }
    }

    private static AvatarSlot createAvatarSlot(@NonNull Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        int size = (int) (38 * density);
        int margin = (int) (6 * density);

        MaterialCardView card = new MaterialCardView(context);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.setMarginEnd(margin);
        card.setLayoutParams(lp);
        card.setRadius(size / 2f);
        card.setCardElevation(0);
        card.setStrokeWidth((int) (1.5f * density));

        FrameLayout fl = new FrameLayout(context);
        fl.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView tv = new TextView(context);
        tv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        tv.setGravity(Gravity.CENTER);
        tv.setTextSize(14);
        Typeface appTypeface = AvatarImageLoader.getAppTypeface(context);
        if (appTypeface != null) {
            tv.setTypeface(appTypeface);
        }

        ImageView iv = new ImageView(context);
        iv.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);

        fl.addView(tv);
        fl.addView(iv);
        card.addView(fl);
        return new AvatarSlot(card, tv, iv);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String getCharacterTypeLabel(GameType gameType, Context context) {
        if (gameType == GameType.ZZZ) {
            return context.getString(R.string.journal_filter_agents);
        }
        return context.getString(R.string.journal_filter_characters);
    }

    private String getWeaponTypeLabel(GameType gameType, Context context) {
        if (gameType == GameType.HSR) {
            return context.getString(R.string.journal_filter_light_cones);
        }
        if (gameType == GameType.ZZZ) {
            return context.getString(R.string.journal_filter_w_engines);
        }
        return context.getString(R.string.journal_filter_weapons);
    }

    public static class BannerViewHolder extends RecyclerView.ViewHolder {
        final TextView tvVersionTitle;
        final MaterialCardView cardStatus;
        final TextView tvStatus;
        final TextView tvTimer;
        final TextView tvDates;
        final TextView tvFiveStarsLabel;
        final TextView tvFiveStars;
        final TextView tvFourStarsLabel;
        final TextView tvFourStars;
        final LinearLayout llFiveStarsAvatars;
        final LinearLayout llFourStarsAvatars;
        final List<AvatarSlot> fiveStarSlots = new ArrayList<>(4);
        final List<AvatarSlot> fourStarSlots = new ArrayList<>(4);

        BannerViewHolder(@NonNull View itemView) {
            super(itemView);
            tvVersionTitle = itemView.findViewById(R.id.tv_banner_version_title);
            cardStatus = itemView.findViewById(R.id.card_banner_status);
            tvStatus = itemView.findViewById(R.id.tv_banner_status);
            tvTimer = itemView.findViewById(R.id.tv_banner_timer);
            tvDates = itemView.findViewById(R.id.tv_banner_dates);
            tvFiveStarsLabel = itemView.findViewById(R.id.tv_five_stars_label);
            tvFiveStars = itemView.findViewById(R.id.tv_five_stars_list);
            tvFourStarsLabel = itemView.findViewById(R.id.tv_four_stars_label);
            tvFourStars = itemView.findViewById(R.id.tv_four_stars_list);
            llFiveStarsAvatars = itemView.findViewById(R.id.ll_five_stars_avatars);
            llFourStarsAvatars = itemView.findViewById(R.id.ll_four_stars_avatars);

            Context context = itemView.getContext();
            if (llFiveStarsAvatars != null) {
                for (int i = 0; i < 3; i++) {
                    AvatarSlot slot = createAvatarSlot(context);
                    slot.card.setVisibility(View.GONE);
                    fiveStarSlots.add(slot);
                    llFiveStarsAvatars.addView(slot.card);
                }
            }
            if (llFourStarsAvatars != null) {
                for (int i = 0; i < 3; i++) {
                    AvatarSlot slot = createAvatarSlot(context);
                    slot.card.setVisibility(View.GONE);
                    fourStarSlots.add(slot);
                    llFourStarsAvatars.addView(slot.card);
                }
            }
        }
    }
}
