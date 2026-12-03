package ru.menshovanton.gachapoint.ui.common;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.content.pm.PackageInfoCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

import java.util.Arrays;
import java.util.List;

import ru.menshovanton.gachapoint.R;

public final class WhatsNewSheetDialog {

    private static final class Entry {
        @DrawableRes
        final int iconRes;
        @ColorRes
        final int badgeBgRes;
        @ColorRes
        final int iconTintRes;
        @StringRes
        final int titleRes;
        @StringRes
        final int descRes;

        Entry(@DrawableRes int iconRes, @ColorRes int badgeBgRes, @ColorRes int iconTintRes,
              @StringRes int titleRes, @StringRes int descRes) {
            this.iconRes = iconRes;
            this.badgeBgRes = badgeBgRes;
            this.iconTintRes = iconTintRes;
            this.titleRes = titleRes;
            this.descRes = descRes;
        }
    }

    private static final List<Entry> CURRENT_RELEASE_ENTRIES = Arrays.asList(
            new Entry(
                    R.drawable.icon_sparkle,
                    R.color.badge_blue_bg,
                    R.color.check,
                    R.string.whats_new_item_onboarding_title,
                    R.string.whats_new_item_onboarding_desc
            ),
            new Entry(
                    R.drawable.icon_subscription,
                    R.color.badge_gold_bg,
                    R.color.rare_legendary,
                    R.string.whats_new_item_sub_restore_title,
                    R.string.whats_new_item_sub_restore_desc
            ),
            new Entry(
                    R.drawable.icon_promocode,
                    R.color.badge_green_bg,
                    R.color.checked,
                    R.string.whats_new_item_promos_title,
                    R.string.whats_new_item_promos_desc
            ),
            new Entry(
                    R.drawable.icon_menu,
                    R.color.badge_blue_bg,
                    R.color.check,
                    R.string.whats_new_item_ui_title,
                    R.string.whats_new_item_ui_desc
            ),
            new Entry(
                    R.drawable.icon_star_rounded,
                    R.color.badge_gold_bg,
                    R.color.rare_legendary,
                    R.string.whats_new_item_perf_title,
                    R.string.whats_new_item_perf_desc
            )
    );

    private WhatsNewSheetDialog() {}

    public static long getCurrentVersionCode(@NonNull Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return PackageInfoCompat.getLongVersionCode(info);
        } catch (PackageManager.NameNotFoundException e) {
            return -1L;
        }
    }

    @NonNull
    public static String getCurrentVersionLabel(@NonNull Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            if (info.versionName != null && !info.versionName.isEmpty()) {
                return "v" + info.versionName;
            }
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return context.getString(R.string.app_version);
    }

    public static void show(@NonNull Context context) {
        BottomSheetDialog dialog = new BottomSheetDialog(context, R.style.ThemeOverlay_GachaPoint_BottomSheetDialog);
        LayoutInflater inflater = LayoutInflater.from(context);
        @SuppressLint("InflateParams")
        View sheetView = inflater.inflate(R.layout.dialog_whats_new_sheet, null);
        dialog.setContentView(sheetView);

        dialog.setOnShowListener(d -> {
            FrameLayout bottomSheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
            if (bottomSheet != null) {
                BottomSheetBehavior<FrameLayout> behavior = BottomSheetBehavior.from(bottomSheet);
                behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
                behavior.setSkipCollapsed(true);
            }
        });

        String versionLabel = getCurrentVersionLabel(context);
        TextView tvSubtitle = sheetView.findViewById(R.id.tv_whats_new_subtitle);
        TextView tvBadge = sheetView.findViewById(R.id.tv_whats_new_version_badge);
        if (tvSubtitle != null) {
            tvSubtitle.setText(context.getString(R.string.whats_new_subtitle, versionLabel));
        }
        if (tvBadge != null) {
            tvBadge.setText(versionLabel);
        }

        LinearLayout entriesContainer = sheetView.findViewById(R.id.ll_whats_new_entries);
        if (entriesContainer != null) {
            populateEntries(context, inflater, entriesContainer);
        }

        View rowFullChangelog = sheetView.findViewById(R.id.row_whats_new_full_changelog);
        if (rowFullChangelog != null) {
            rowFullChangelog.setOnClickListener(v ->
                    ChromeCustomTabsHelper.openUrl(context, context.getString(R.string.changelog_url)));
        }

        View rowTelegram = sheetView.findViewById(R.id.row_whats_new_telegram);
        if (rowTelegram != null) {
            rowTelegram.setOnClickListener(v ->
                    ChromeCustomTabsHelper.openUrl(context, context.getString(R.string.telegram_url)));
        }

        View rowBoosty = sheetView.findViewById(R.id.row_whats_new_boosty);
        if (rowBoosty != null) {
            rowBoosty.setOnClickListener(v ->
                    ChromeCustomTabsHelper.openUrl(context, context.getString(R.string.boosty_url)));
        }

        MaterialButton btnClose = sheetView.findViewById(R.id.btn_whats_new_close);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private static void populateEntries(
            @NonNull Context context,
            @NonNull LayoutInflater inflater,
            @NonNull LinearLayout container
    ) {
        int dividerColor = ContextCompat.getColor(context, R.color.divider_color);
        int marginHorizontal = (int) (16 * context.getResources().getDisplayMetrics().density);
        int dividerHeight = Math.max(1, (int) context.getResources().getDisplayMetrics().density);

        for (int i = 0; i < CURRENT_RELEASE_ENTRIES.size(); i++) {
            Entry entry = CURRENT_RELEASE_ENTRIES.get(i);
            View itemView = inflater.inflate(R.layout.item_whats_new_entry, container, false);

            MaterialCardView badge = itemView.findViewById(R.id.mcv_whats_new_icon_badge);
            ImageView icon = itemView.findViewById(R.id.iv_whats_new_entry_icon);
            TextView title = itemView.findViewById(R.id.tv_whats_new_entry_title);
            TextView desc = itemView.findViewById(R.id.tv_whats_new_entry_desc);

            badge.setCardBackgroundColor(ContextCompat.getColor(context, entry.badgeBgRes));
            icon.setImageResource(entry.iconRes);
            icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, entry.iconTintRes)));
            title.setText(entry.titleRes);
            desc.setText(entry.descRes);

            container.addView(itemView);

            if (i < CURRENT_RELEASE_ENTRIES.size() - 1) {
                View divider = new View(context);
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dividerHeight
                );
                params.setMarginStart(marginHorizontal);
                params.setMarginEnd(marginHorizontal);
                divider.setLayoutParams(params);
                divider.setBackgroundColor(dividerColor);
                container.addView(divider);
            }
        }
    }
}
