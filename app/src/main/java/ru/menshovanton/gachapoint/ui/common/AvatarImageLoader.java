package ru.menshovanton.gachapoint.ui.common;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.res.ResourcesCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;

import ru.menshovanton.gachapoint.R;

public final class AvatarImageLoader {

    private static volatile Typeface cachedAppTypeface;
    private static volatile boolean typefaceAttempted = false;

    private AvatarImageLoader() {}

    @Nullable
    public static Typeface getAppTypeface(@NonNull Context context) {
        if (!typefaceAttempted) {
            synchronized (AvatarImageLoader.class) {
                if (!typefaceAttempted) {
                    try {
                        cachedAppTypeface = ResourcesCompat.getFont(context.getApplicationContext(), R.font.genshin_font);
                    } catch (Exception ignored) {
                        cachedAppTypeface = null;
                    }
                    typefaceAttempted = true;
                }
            }
        }
        return cachedAppTypeface;
    }

    public static void loadAvatar(
            @NonNull Context context,
            @Nullable String iconUrl,
            @NonNull String displayName,
            @Nullable ImageView ivAvatar,
            @Nullable TextView tvLetter
    ) {
        if (context instanceof android.app.Activity) {
            android.app.Activity activity = (android.app.Activity) context;
            if (activity.isDestroyed() || activity.isFinishing()) {
                return;
            }
        }

        String cleanName = displayName.trim();
        String letter = !cleanName.isEmpty() ? String.valueOf(cleanName.charAt(0)).toUpperCase(java.util.Locale.ROOT) : "•";

        if (tvLetter != null) {
            tvLetter.setText(letter);
            Typeface typeface = getAppTypeface(context);
            if (typeface != null) {
                tvLetter.setTypeface(typeface);
            }
        }

        if (ivAvatar == null) {
            if (tvLetter != null) {
                tvLetter.setVisibility(View.VISIBLE);
            }
            return;
        }

        if (iconUrl == null || iconUrl.trim().isEmpty()) {
            Glide.with(context).clear(ivAvatar);
            ivAvatar.setImageDrawable(null);
            ivAvatar.setVisibility(View.GONE);
            if (tvLetter != null) {
                tvLetter.setVisibility(View.VISIBLE);
            }
            return;
        }

        if (tvLetter != null) {
            tvLetter.setVisibility(View.VISIBLE);
        }
        ivAvatar.setVisibility(View.INVISIBLE);

        String targetUrl = iconUrl.trim();

        Glide.with(context)
                .load(targetUrl)
                .diskCacheStrategy(com.bumptech.glide.load.engine.DiskCacheStrategy.ALL)
                .format(com.bumptech.glide.load.DecodeFormat.PREFER_ARGB_8888)
                .override(256, 256)
                .circleCrop()
                .listener(new RequestListener<>() {
                    @Override
                    public boolean onLoadFailed(
                            @Nullable GlideException e,
                            Object model,
                            @NonNull Target<Drawable> target,
                            boolean isFirstResource
                    ) {
                        ivAvatar.setImageDrawable(null);
                        ivAvatar.setVisibility(View.GONE);
                        if (tvLetter != null) {
                            tvLetter.setVisibility(View.VISIBLE);
                        }
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(
                            @NonNull Drawable resource,
                            @NonNull Object model,
                            Target<Drawable> target,
                            @NonNull DataSource dataSource,
                            boolean isFirstResource
                    ) {
                        ivAvatar.setVisibility(View.VISIBLE);
                        if (tvLetter != null) {
                            tvLetter.setVisibility(View.GONE);
                        }
                        return false;
                    }
                })
                .into(ivAvatar);
    }
}
