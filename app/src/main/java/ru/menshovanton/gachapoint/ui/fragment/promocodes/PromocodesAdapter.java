package ru.menshovanton.gachapoint.ui.fragment.promocodes;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.network.DataSyncConfig;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.models.PromoCode;
import ru.menshovanton.gachapoint.ui.common.ChromeCustomTabsHelper;
import ru.menshovanton.gachapoint.ui.common.HapticHelper;

public class PromocodesAdapter extends RecyclerView.Adapter<PromocodesAdapter.PromocodeViewHolder> {

    public interface OnRedeemedListener {
        void onRedeemed(PromoCode promoCode, boolean isRedeemed);
    }

    public interface OnExpiredListener {
        void onToggleExpired(PromoCode promoCode);
    }

    private static final class PromoUiModel {
        final PromoCode promoCode;
        final String id;
        final String code;
        final String status;
        final boolean isRedeemed;
        final boolean isExpired;
        final boolean isExpiredByUser;
        final boolean isPermanent;
        final boolean isStream;
        final boolean isNew;
        final boolean hasGems;
        final long remainingHours;

        PromoUiModel(@NonNull PromoCode promoCode) {
            this.promoCode = promoCode;
            this.id = promoCode.getId();
            this.code = promoCode.getCode();
            this.status = promoCode.getStatus();
            this.isRedeemed = promoCode.isRedeemed();
            this.isExpired = promoCode.isExpired();
            this.isExpiredByUser = promoCode.isExpiredByUser();
            this.isPermanent = promoCode.isPermanent();
            this.isStream = promoCode.isStream();
            this.isNew = promoCode.isNew();
            this.hasGems = promoCode.hasGems();
            this.remainingHours = this.isExpired ? -1L : promoCode.getRemainingHours();
        }
    }

    private final GameType gameType;
    private final OnRedeemedListener onRedeemedListener;
    private final OnExpiredListener onExpiredListener;
    private final List<PromoUiModel> items = new ArrayList<>();

    public PromocodesAdapter(GameType gameType, OnRedeemedListener onRedeemedListener, OnExpiredListener onExpiredListener) {
        this.gameType = gameType;
        this.onRedeemedListener = onRedeemedListener;
        this.onExpiredListener = onExpiredListener;
    }

    public PromoCode getItemAt(int position) {
        if (position >= 0 && position < items.size()) {
            return items.get(position).promoCode;
        }
        return null;
    }

    public void submitList(List<PromoCode> newItems) {
        List<PromoUiModel> nextModels = new ArrayList<>();
        if (newItems != null) {
            for (PromoCode item : newItems) {
                if (item != null) {
                    nextModels.add(new PromoUiModel(item));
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
                return items.get(oldItemPosition).id.equals(nextModels.get(newItemPosition).id);
            }

            @Override
            public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                PromoUiModel oldItem = items.get(oldItemPosition);
                PromoUiModel newItem = nextModels.get(newItemPosition);
                return oldItem.isRedeemed == newItem.isRedeemed
                        && oldItem.isExpired == newItem.isExpired
                        && oldItem.isExpiredByUser == newItem.isExpiredByUser
                        && oldItem.remainingHours == newItem.remainingHours
                        && Objects.equals(oldItem.code, newItem.code)
                        && Objects.equals(oldItem.status, newItem.status);
            }
        });

        items.clear();
        items.addAll(nextModels);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public PromocodeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_promocode, parent, false);
        return new PromocodeViewHolder(view, this);
    }

    @Override
    public void onBindViewHolder(@NonNull PromocodeViewHolder holder, int position) {
        PromoUiModel model = items.get(position);
        PromoCode code = model.promoCode;
        Context context = holder.itemView.getContext();

        holder.tvCode.setText(model.code);
        holder.tvRewardsDescription.setText(code.getRewardsDescription(context));

        if (gameType != null && model.hasGems) {
            holder.ivRewardIcon.setImageResource(gameType.getPrimaryCurrencyDrawableResId());
            holder.ivRewardIcon.setVisibility(View.VISIBLE);
        } else {
            holder.ivRewardIcon.setVisibility(View.GONE);
        }

        setupStatusBadge(holder, model, context);

        if (model.isExpired) {
            holder.cardPromocode.setAlpha(0.40f);
        } else if (model.isRedeemed) {
            holder.cardPromocode.setAlpha(0.55f);
        } else {
            holder.cardPromocode.setAlpha(1.0f);
        }

        if (holder.cardRedeemedBadge != null) {
            holder.cardRedeemedBadge.setVisibility(model.isRedeemed ? View.VISIBLE : View.GONE);
        }

        holder.resetCopyState();
    }

    private void setupStatusBadge(@NonNull PromocodeViewHolder holder, @NonNull PromoUiModel model, @NonNull Context context) {
        boolean isExpired = model.isExpired;

        if (holder.cardExpiredBadge != null) {
            holder.cardExpiredBadge.setVisibility(isExpired ? View.VISIBLE : View.GONE);
        }

        if (isExpired) {
            holder.cardStatusBadge.setVisibility(View.GONE);
            return;
        }

        String status = model.status;
        long remainingHours = model.remainingHours;
        if ("STREAM".equalsIgnoreCase(status) || model.isStream) {
            if (remainingHours > 0 && remainingHours <= 24) {
                holder.tvStatusBadge.setText(context.getString(R.string.promocode_status_stream_burning, (int) remainingHours));
            } else {
                holder.tvStatusBadge.setText(R.string.promocode_status_stream);
            }
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            holder.cardStatusBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_gold_bg)));
            holder.cardStatusBadge.setVisibility(View.VISIBLE);
        } else if (!model.isPermanent && remainingHours >= 0 && remainingHours < 24) {
            holder.tvStatusBadge.setText(context.getString(R.string.promocode_status_stream_burning, (int) Math.max(1, remainingHours)));
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            holder.cardStatusBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_gold_bg)));
            holder.cardStatusBadge.setVisibility(View.VISIBLE);
        } else if ("NEW".equalsIgnoreCase(status) || model.isNew) {
            holder.tvStatusBadge.setText(R.string.promocode_status_new);
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.checked));
            holder.cardStatusBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_green_bg)));
            holder.cardStatusBadge.setVisibility(View.VISIBLE);
        } else if ("PERMANENT".equalsIgnoreCase(status)) {
            holder.tvStatusBadge.setText(R.string.promocode_status_permanent);
            holder.tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
            holder.cardStatusBadge.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.pull_pity_badge_bg)));
            holder.cardStatusBadge.setVisibility(View.VISIBLE);
        } else {
            holder.cardStatusBadge.setVisibility(View.GONE);
        }
    }

    private void showPromocodeActionsSheet(Context context, PromoCode code, boolean isRedeemed) {
        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog =
                new com.google.android.material.bottomsheet.BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        sheetDialog.setContentView(R.layout.dialog_promocode_actions_sheet);

        TextView tvCode = sheetDialog.findViewById(R.id.tv_sheet_promocode);
        TextView tvRewards = sheetDialog.findViewById(R.id.tv_sheet_rewards);
        TextView tvRedeemedTitle = sheetDialog.findViewById(R.id.tv_sheet_redeemed_title);
        ImageView ivRedeemedIcon = sheetDialog.findViewById(R.id.iv_sheet_redeemed_icon);
        View rowRedeemed = sheetDialog.findViewById(R.id.row_toggle_redeemed);
        View rowExpired = sheetDialog.findViewById(R.id.row_report_expired);
        View rowShare = sheetDialog.findViewById(R.id.row_share_code);

        if (tvCode != null) tvCode.setText(code.getCode());
        if (tvRewards != null) tvRewards.setText(code.getRewardsDescription(context));
        if (tvRedeemedTitle != null) {
            tvRedeemedTitle.setText(isRedeemed ? R.string.promocode_menu_unredeemed : R.string.promocode_menu_redeemed);
        }
        if (ivRedeemedIcon != null) {
            ivRedeemedIcon.setImageResource(isRedeemed ? R.drawable.icon_cross : R.drawable.icon_check);
        }

        if (rowRedeemed != null) {
            rowRedeemed.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                sheetDialog.dismiss();
                if (onRedeemedListener != null) {
                    onRedeemedListener.onRedeemed(code, !isRedeemed);
                }
            });
        }

        if (rowExpired != null) {
            rowExpired.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                sheetDialog.dismiss();
                if (onExpiredListener != null) {
                    onExpiredListener.onToggleExpired(code);
                }
            });
        }

        if (rowShare != null) {
            rowShare.setOnClickListener(v -> {
                HapticHelper.performClickHaptic(context, v);
                sheetDialog.dismiss();
                String gName = gameType != null ? context.getString(gameType.getDisplayNameResId()) : "";
                String shareText = context.getString(R.string.promocode_share_template, gName, code.getCode(), code.getRewardsDescription(context));
                android.content.Intent shareIntent = new android.content.Intent(android.content.Intent.ACTION_SEND);
                shareIntent.setType("text/plain");
                shareIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareText);
                context.startActivity(android.content.Intent.createChooser(shareIntent, context.getString(R.string.promocode_menu_share)));
            });
        }

        sheetDialog.show();
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public static class PromocodeViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardPromocode;
        final TextView tvCode;
        final MaterialCardView cardExpiredBadge;
        final MaterialCardView cardStatusBadge;
        final TextView tvStatusBadge;
        final MaterialCardView cardRedeemedBadge;
        final ImageButton btnPromocodeOptions;
        final ImageView ivRewardIcon;
        final TextView tvRewardsDescription;
        final MaterialButton btnCopy;
        final MaterialButton btnActivate;
        private final Runnable resetCopyRunnable;

        public PromocodeViewHolder(@NonNull View itemView) {
            this(itemView, null);
        }

        PromocodeViewHolder(@NonNull View itemView, @Nullable PromocodesAdapter adapter) {
            super(itemView);
            cardPromocode = itemView.findViewById(R.id.card_promocode);
            tvCode = itemView.findViewById(R.id.tv_code);
            cardExpiredBadge = itemView.findViewById(R.id.card_expired_badge);
            cardStatusBadge = itemView.findViewById(R.id.card_status_badge);
            tvStatusBadge = itemView.findViewById(R.id.tv_status_badge);
            cardRedeemedBadge = itemView.findViewById(R.id.card_redeemed_badge);
            btnPromocodeOptions = itemView.findViewById(R.id.btn_promocode_options);
            ivRewardIcon = itemView.findViewById(R.id.iv_reward_icon);
            tvRewardsDescription = itemView.findViewById(R.id.tv_rewards_description);
            btnCopy = itemView.findViewById(R.id.btn_copy);
            btnActivate = itemView.findViewById(R.id.btn_activate);
            resetCopyRunnable = this::resetCopyState;

            if (adapter == null) {
                return;
            }

            if (btnPromocodeOptions != null) {
                btnPromocodeOptions.setOnClickListener(v -> {
                    int pos = getBindingAdapterPosition();
                    if (pos == RecyclerView.NO_POSITION) return;
                    PromoCode code = adapter.getItemAt(pos);
                    if (code == null) return;
                    Context context = v.getContext();
                    HapticHelper.performClickHaptic(context, v);
                    adapter.showPromocodeActionsSheet(context, code, code.isRedeemed());
                });
            }

            cardPromocode.setOnLongClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return false;
                PromoCode code = adapter.getItemAt(pos);
                if (code == null) return false;
                HapticHelper.performClickHaptic(v.getContext(), v);
                if (adapter.onExpiredListener != null) {
                    adapter.onExpiredListener.onToggleExpired(code);
                    return true;
                }
                return false;
            });

            btnCopy.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                PromoCode code = adapter.getItemAt(pos);
                if (code == null) return;
                Context context = v.getContext();
                ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    ClipData clip = ClipData.newPlainText("PromoCode", code.getCode());
                    cm.setPrimaryClip(clip);
                    HapticHelper.performClickHaptic(context, v);
                    showCopiedFeedback();
                }
            });

            btnActivate.setOnClickListener(v -> {
                int pos = getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                PromoCode code = adapter.getItemAt(pos);
                if (code == null) return;
                Context context = v.getContext();
                HapticHelper.performClickHaptic(context, v);
                String url = DataSyncConfig.getOfficialRedeemUrl(
                        adapter.gameType != null ? adapter.gameType : GameType.GENSHIN,
                        code.getCode()
                );
                if (url != null) {
                    ChromeCustomTabsHelper.openUrl(context, url);
                }
            });
        }

        void showCopiedFeedback() {
            btnCopy.removeCallbacks(resetCopyRunnable);
            btnCopy.setText(R.string.promocode_copied_short);
            btnCopy.setIconResource(R.drawable.icon_check);
            btnCopy.postDelayed(resetCopyRunnable, 1500L);
        }

        void resetCopyState() {
            btnCopy.removeCallbacks(resetCopyRunnable);
            btnCopy.setText(R.string.promocode_copy);
            btnCopy.setIconResource(R.drawable.ic_copy);
        }
    }
}
