package ru.menshovanton.gachapoint.ui.common;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Color;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.fragment.app.Fragment;

import com.google.android.material.snackbar.Snackbar;

import ru.menshovanton.gachapoint.R;

public final class UiMessageHelper {

    private UiMessageHelper() {
    }

    public static void show(@Nullable Fragment fragment, @StringRes int resId) {
        if (fragment == null || !fragment.isAdded() || fragment.getContext() == null) return;
        show(fragment, fragment.getString(resId));
    }

    public static void show(@Nullable Fragment fragment, @Nullable CharSequence message) {
        if (fragment == null || !fragment.isAdded() || message == null) return;
        View rootView = fragment.getView();
        if (rootView == null) return;
        show(rootView, findBottomBarAnchor(fragment.getActivity()), message, 0, null);
    }

    public static void showWithAction(
            @Nullable Fragment fragment,
            @StringRes int resId,
            @StringRes int actionResId,
            @NonNull View.OnClickListener action
    ) {
        if (fragment == null || !fragment.isAdded() || fragment.getContext() == null) return;
        showWithAction(fragment, fragment.getString(resId), actionResId, action);
    }

    public static void showWithAction(
            @Nullable Fragment fragment,
            @Nullable CharSequence message,
            @StringRes int actionResId,
            @NonNull View.OnClickListener action
    ) {
        if (fragment == null || !fragment.isAdded() || message == null) return;
        View rootView = fragment.getView();
        if (rootView == null) return;
        show(rootView, findBottomBarAnchor(fragment.getActivity()), message, actionResId, action);
    }

    public static void show(@Nullable View rootView, @StringRes int resId) {
        if (rootView == null) return;
        show(rootView, null, rootView.getContext().getString(resId), 0, null);
    }

    public static void show(@Nullable View rootView, @Nullable CharSequence message) {
        if (rootView == null || message == null) return;
        show(rootView, null, message, 0, null);
    }

    public static void shake(@Nullable View view) {
        if (view == null) return;
        ObjectAnimator animator = ObjectAnimator.ofFloat(
                view,
                "translationX",
                0f, -12f, 12f, -8f, 8f, -4f, 4f, 0f
        );
        animator.setDuration(320L);
        animator.start();
    }

    @SuppressLint("RestrictedApi")
    private static void show(
            @NonNull View rootView,
            @Nullable View anchorView,
            @NonNull CharSequence message,
            @StringRes int actionResId,
            @Nullable View.OnClickListener action
    ) {
        Snackbar snackbar = Snackbar.make(rootView, "", Snackbar.LENGTH_SHORT);
        if (anchorView != null) {
            snackbar.setAnchorView(anchorView);
        }

        ViewGroup snackbarLayout = (ViewGroup) snackbar.getView();
        snackbarLayout.setBackgroundColor(Color.TRANSPARENT);
        snackbarLayout.setElevation(0f);
        snackbarLayout.setPadding(0, 0, 0, 0);
        snackbarLayout.removeAllViews();

        View bannerView = LayoutInflater.from(snackbarLayout.getContext())
                .inflate(R.layout.view_ui_message_banner, snackbarLayout, false);

        TextView tvMessage = bannerView.findViewById(R.id.tv_ui_message);
        TextView btnAction = bannerView.findViewById(R.id.btn_ui_message_action);

        tvMessage.setText(message);

        if (actionResId != 0 && action != null) {
            btnAction.setText(actionResId);
            btnAction.setVisibility(View.VISIBLE);
            btnAction.setOnClickListener(v -> {
                action.onClick(v);
                snackbar.dismiss();
            });
        } else {
            btnAction.setVisibility(View.GONE);
        }

        snackbarLayout.addView(bannerView);

        ViewGroup.LayoutParams lp = snackbarLayout.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
            mlp.setMargins(0, 0, 0, 0);
            int maxWidth = snackbarLayout.getResources().getDimensionPixelSize(R.dimen.screen_content_max_width);
            if (anchorView != null && anchorView.getWidth() > 0) {
                int horizontalPadding = bannerView.getPaddingLeft() + bannerView.getPaddingRight();
                mlp.width = anchorView.getWidth() + horizontalPadding;
            } else {
                mlp.width = ViewGroup.LayoutParams.MATCH_PARENT;
            }
            if (mlp instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) mlp).gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            } else if (mlp instanceof CoordinatorLayout.LayoutParams) {
                ((CoordinatorLayout.LayoutParams) mlp).gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            }
            if (mlp.width == ViewGroup.LayoutParams.MATCH_PARENT) {
                View card = bannerView.findViewById(R.id.mcv_ui_message);
                if (card != null && maxWidth > 0) {
                    bannerView.post(() -> {
                        if (card.getWidth() > maxWidth) {
                            ViewGroup.LayoutParams cardLp = card.getLayoutParams();
                            cardLp.width = maxWidth;
                            card.setLayoutParams(cardLp);
                        }
                    });
                }
            }
            snackbarLayout.setLayoutParams(mlp);
        }

        snackbar.show();
    }

    @Nullable
    private static View findBottomBarAnchor(@Nullable Activity activity) {
        if (activity == null) return null;
        View bottomBar = activity.findViewById(R.id.mcv_bottom_bar);
        if (bottomBar != null && bottomBar.getVisibility() == View.VISIBLE) {
            return bottomBar;
        }
        return null;
    }
}
