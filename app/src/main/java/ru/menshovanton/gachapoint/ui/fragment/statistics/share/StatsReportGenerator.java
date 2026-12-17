package ru.menshovanton.gachapoint.ui.fragment.statistics.share;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.core.content.FileProvider;
import androidx.core.content.res.ResourcesCompat;

import com.bumptech.glide.Glide;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.BannerInfo;
import ru.menshovanton.gachapoint.domain.models.CatalogItem;
import ru.menshovanton.gachapoint.ui.fragment.statistics.adapter.RecentFiveStarAdapter;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.CharacterRecords;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.EconomyStatisticsData;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.FiveStarDropItem;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.LuckAssessment;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PityBucket;
import ru.menshovanton.gachapoint.ui.fragment.statistics.model.PullsStatisticsData;

public final class StatsReportGenerator {

    private static final ExecutorService RENDER_EXECUTOR = Executors.newSingleThreadExecutor();

    private static final int CARD_BG_TOP = Color.parseColor("#0B0D12");
    private static final int CARD_BG_BOTTOM = Color.parseColor("#11141C");
    private static final int GLASS_BG = Color.argb(13, 255, 255, 255);
    private static final int GLASS_STROKE = Color.argb(22, 255, 255, 255);
    private static final int OUTER_STROKE = Color.argb(20, 255, 255, 255);
    private static final int TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private static final int TEXT_MUTED = Color.parseColor("#94A3B8");
    private static final int COLOR_EARLY = Color.parseColor("#34D399");
    private static final int COLOR_NORMAL = Color.parseColor("#60A5FA");
    private static final int COLOR_SOFT = Color.parseColor("#FBBF24");
    private static final int COLOR_HARD = Color.parseColor("#F87171");
    private static final int COLOR_GOLD_RING = Color.argb(95, 234, 179, 8);
    private static final int COLOR_PURPLE_RING = Color.argb(115, 168, 85, 247);
    private static final int COLOR_PURPLE_TEXT = Color.parseColor("#A855F7");

    public interface BitmapCallback {
        void onSuccess(Bitmap bitmap);
        void onError(Exception e);
    }

    public interface ShareCallback {
        void onSuccess(Intent shareIntent);
        void onError(Exception e);
    }

    public interface SaveGalleryCallback {
        void onSuccess();
        void onError(Exception e);
    }

    private StatsReportGenerator() {}

    public static void renderBitmapAsync(
            Context context,
            PullsStatisticsData pullsData,
            EconomyStatisticsData economyData,
            ShareCardConfig config,
            BitmapCallback callback
    ) {
        Context appContext = context.getApplicationContext();
        Configuration configCopy = new Configuration(context.getResources().getConfiguration());
        Context localizedAppContext = appContext.createConfigurationContext(configCopy);
        RENDER_EXECUTOR.execute(() -> {
            try {
                Bitmap bitmap = createBitmap(localizedAppContext, appContext, pullsData, economyData, config);
                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onSuccess(bitmap));
                }
            } catch (Exception e) {
                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onError(e));
                }
            }
        });
    }

    public static void shareBitmap(Context context, Bitmap bitmap, GameType gameType, ShareCallback callback) {
        if (bitmap == null) {
            if (callback != null) callback.onError(new IllegalStateException("Bitmap is null"));
            return;
        }
        Context appContext = context.getApplicationContext();
        String chooserTitle = context.getString(R.string.stat_share_chooser_title);
        RENDER_EXECUTOR.execute(() -> {
            try {
                File cachePath = new File(appContext.getCacheDir(), "shared_stats");
                if (!cachePath.exists()) {
                    cachePath.mkdirs();
                }
                GameType safeGame = gameType != null ? gameType : GameType.GENSHIN;
                File imageFile = new File(cachePath, "gachapoint_" + safeGame.name().toLowerCase(Locale.ROOT) + "_stats.png");
                try (FileOutputStream stream = new FileOutputStream(imageFile)) {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
                }

                Uri contentUri = FileProvider.getUriForFile(
                        appContext,
                        appContext.getPackageName() + ".fileprovider",
                        imageFile
                );

                Intent shareIntent = new Intent(Intent.ACTION_SEND);
                shareIntent.setType("image/png");
                shareIntent.putExtra(Intent.EXTRA_STREAM, contentUri);
                shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                Intent chooser = Intent.createChooser(shareIntent, chooserTitle);
                chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onSuccess(chooser));
                }
            } catch (Exception e) {
                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onError(e));
                }
            }
        });
    }

    public static void saveBitmapToGallery(Context context, Bitmap bitmap, GameType gameType, SaveGalleryCallback callback) {
        if (bitmap == null) {
            if (callback != null) callback.onError(new IllegalStateException("Bitmap is null"));
            return;
        }
        Context appContext = context.getApplicationContext();
        RENDER_EXECUTOR.execute(() -> {
            try {
                GameType safeGame = gameType != null ? gameType : GameType.GENSHIN;
                String fileName = "GachaPoint_" + safeGame.name() + "_" + System.currentTimeMillis() + ".png";

                ContentValues values = new ContentValues();
                values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/GachaPoint");
                    values.put(MediaStore.Images.Media.IS_PENDING, 1);
                }

                ContentResolver resolver = appContext.getContentResolver();
                Uri uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                if (uri == null) {
                    throw new IOException("Failed to create MediaStore entry");
                }

                try (OutputStream out = resolver.openOutputStream(uri)) {
                    if (out == null || !bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw new IOException("Failed to save image bytes");
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear();
                    values.put(MediaStore.Images.Media.IS_PENDING, 0);
                    resolver.update(uri, values, null, null);
                }

                if (callback != null) {
                    AppDatabase.postToMain(callback::onSuccess);
                }
            } catch (Exception e) {
                if (callback != null) {
                    AppDatabase.postToMain(() -> callback.onError(e));
                }
            }
        });
    }

    private static Bitmap createBitmap(
            Context localizedContext,
            Context appContext,
            PullsStatisticsData pullsData,
            EconomyStatisticsData economyData,
            ShareCardConfig config
    ) {
        ShareCardConfig safeConfig = config != null
                ? config
                : new ShareCardConfig(ShareCardConfig.ShareCardMode.PULLS, null, true);

        if (safeConfig.getMode() == ShareCardConfig.ShareCardMode.ECONOMY && economyData != null) {
            return createEconomyBitmap(localizedContext, economyData);
        }
        return createPullsBitmap(localizedContext, appContext, pullsData, safeConfig);
    }

    private static Bitmap createPullsBitmap(
            Context context,
            Context appContext,
            PullsStatisticsData data,
            ShareCardConfig config
    ) {
        int width = 1080;
        int fiveCount = data != null ? data.getFiveStarCount() : 0;
        List<FiveStarDropItem> recent = data != null && data.getRecentFiveStars() != null
                ? data.getRecentFiveStars()
                : java.util.Collections.emptyList();
        int showcaseCount = Math.min(6, recent.size());
        List<FiveStarDropItem> showcaseItems = recent.subList(0, showcaseCount);

        boolean showShowcase = fiveCount > 0 && showcaseCount > 0;
        CharacterRecords records = data != null ? data.getRecords() : null;
        boolean hasRecords = showShowcase && records != null && records.getLuckiestFiveStar() != null;

        float histogramBottom = 410f + 270f;
        float showcaseTop = 706f;
        float footerTop;
        float recordsSectionTop = 0f;
        float recordsStripH = 92f;

        if (showShowcase) {
            int showcaseRows = (showcaseCount + 1) / 2;
            float showcaseContentH = showcaseRows * 98f + (showcaseRows - 1) * 16f;
            float afterShowcaseY = showcaseTop + 44f + showcaseContentH;
            recordsSectionTop = afterShowcaseY + 26f;
            float afterRecordsY = hasRecords ? (recordsSectionTop + 46f + recordsStripH) : afterShowcaseY;
            footerTop = afterRecordsY + 28f;
        } else {
            footerTop = histogramBottom + 28f;
        }

        int height = Math.round(footerTop + 90f);

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Typeface font = loadFont(context);
        GameType gameType = data != null && data.getGameType() != null ? data.getGameType() : GameType.GENSHIN;

        drawBaseBackground(canvas, width, height, gameType);

        float padH = 56f;
        float contentW = width - 2f * padH;

        String legendaryRank = RareType.LEGENDARY.getDisplayRank(gameType, context);
        String epicRank = RareType.EPIC.getDisplayRank(gameType, context);

        String bannerPillText = (data == null || data.getBannerFilter().isAll())
                ? context.getString(R.string.stat_share_all_banners)
                : gameType.getBannerLabel(context, data.getBannerFilter().getDbKey());
        LuckAssessment luck = data != null ? data.getLuck() : null;
        drawHeader(canvas, context, font, gameType, padH, contentW, bannerPillText, luck);

        drawPullsHeroRow(canvas, context, font, gameType, data, config.isShowCurrency(), legendaryRank, epicRank, padH, contentW);

        drawHistogramCard(canvas, context, font, gameType, data, legendaryRank, padH, contentW);

        if (showShowcase) {
            Map<String, Bitmap> avatarMap = loadAvatarsForPullsCard(appContext, showcaseItems, records);
            drawRecentShowcase(canvas, context, font, gameType, showcaseItems, recent.size(), legendaryRank, avatarMap, padH, showcaseTop, contentW);
            if (hasRecords) {
                drawRecordsStrip(canvas, context, font, records, epicRank, avatarMap, padH, recordsSectionTop, contentW, recordsStripH);
            }
        }

        drawFooter(canvas, context, font, width, padH, contentW, footerTop);

        return bitmap;
    }

    private static Bitmap createEconomyBitmap(Context context, EconomyStatisticsData data) {
        int width = 1080;
        int height = 1080;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Typeface font = loadFont(context);
        GameType gameType = data.getGameType() != null ? data.getGameType() : GameType.GENSHIN;

        drawBaseBackground(canvas, width, height, gameType);

        float padH = 56f;
        float contentW = width - 2f * padH;

        drawHeader(canvas, context, font, gameType, padH, contentW, context.getString(R.string.stat_tab_economy), null);

        RectF wealthRect = new RectF(padH, 198f, padH + contentW, 418f);
        drawGlassCard(canvas, wealthRect, 26f);

        Paint textPaint = createTextPaint(font);
        textPaint.setColor(TEXT_MUTED);
        textPaint.setTextSize(22f);
        canvas.drawText(context.getString(R.string.stat_total_value_title), padH + 32f, 246f, textPaint);

        Bitmap currencyIcon = BitmapFactory.decodeResource(context.getResources(), gameType.getCurrencyIconResId());
        float numStartX = padH + 32f;
        if (currencyIcon != null) {
            Bitmap scaled = Bitmap.createScaledBitmap(currencyIcon, 56, 56, true);
            canvas.drawBitmap(scaled, padH + 32f, 272f, createBitmapPaint());
            recycleTempBitmaps(currencyIcon, scaled);
            numStartX += 72f;
        }

        textPaint.setColor(TEXT_PRIMARY);
        textPaint.setTextSize(56f);
        textPaint.setFakeBoldText(true);
        String wealthStr = formatNumber(data.getTotalTrackedCurrency());
        canvas.drawText(wealthStr, numStartX, 320f, textPaint);

        Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        divPaint.setColor(GLASS_STROKE);
        divPaint.setStrokeWidth(1.5f);
        canvas.drawLine(padH + 32f, 354f, padH + contentW - 32f, 354f, divPaint);

        long savedCurrency = (long) data.getTotalProgressPulls() * gameType.getPullCost();
        long spentCurrency = Math.max(0L, data.getTotalTrackedCurrency() - savedCurrency);

        textPaint.setColor(TEXT_PRIMARY);
        textPaint.setTextSize(22f);
        textPaint.setFakeBoldText(false);
        canvas.drawText(context.getString(R.string.stat_wealth_spent_label, formatNumber(spentCurrency)), padH + 32f, 392f, textPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(context.getString(R.string.stat_wealth_saved_label, formatNumber(savedCurrency)), padH + contentW - 32f, 392f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);

        RectF savingsRect = new RectF(padH, 444f, padH + contentW, 714f);
        drawGlassCard(canvas, savingsRect, 26f);

        textPaint.setColor(TEXT_PRIMARY);
        textPaint.setTextSize(24f);
        textPaint.setFakeBoldText(true);
        canvas.drawText(context.getString(R.string.stat_savings_sources_title), padH + 32f, 492f, textPaint);

        textPaint.setColor(TEXT_MUTED);
        textPaint.setTextSize(21f);
        textPaint.setFakeBoldText(false);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(context.getString(R.string.stat_share_economy_saved_fmt, data.getTotalProgressPulls(), data.getTargetPulls()), padH + contentW - 32f, 492f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);

        float sBarLeft = padH + 32f;
        float sBarW = contentW - 64f;
        float sBarTop = 526f;
        float sBarH = 22f;
        RectF sTrack = new RectF(sBarLeft, sBarTop, sBarLeft + sBarW, sBarTop + sBarH);
        Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trackPaint.setColor(Color.parseColor("#222B3A"));
        canvas.drawRoundRect(sTrack, 11f, 11f, trackPaint);

        float sTotal = data.getManualPulls() + data.getSubsPulls() + data.getDailiesPulls();
        if (sTotal > 0f) {
            int saveClip = canvas.save();
            Path clip = new Path();
            clip.addRoundRect(sTrack, 11f, 11f, Path.Direction.CW);
            canvas.clipPath(clip);
            Paint segPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            float curX = sBarLeft;
            float mW = (data.getManualPulls() / sTotal) * sBarW;
            if (mW > 0f) {
                segPaint.setColor(COLOR_NORMAL);
                canvas.drawRect(curX, sBarTop, curX + mW, sBarTop + sBarH, segPaint);
                curX += mW;
            }
            float subW = (data.getSubsPulls() / sTotal) * sBarW;
            if (subW > 0f) {
                segPaint.setColor(COLOR_SOFT);
                canvas.drawRect(curX, sBarTop, curX + subW, sBarTop + sBarH, segPaint);
                curX += subW;
            }
            float dW = (data.getDailiesPulls() / sTotal) * sBarW;
            if (dW > 0f) {
                segPaint.setColor(COLOR_EARLY);
                canvas.drawRect(curX, sBarTop, curX + dW, sBarTop + sBarH, segPaint);
            }
            canvas.restoreToCount(saveClip);
        }

        float colW = sBarW / 3f;
        drawEconomySourceColumn(canvas, context, font, sBarLeft, COLOR_NORMAL, context.getString(R.string.stat_source_manual), data.getManualPulls());
        drawEconomySourceColumn(canvas, context, font, sBarLeft + colW, COLOR_SOFT, context.getString(R.string.stat_source_subs), data.getSubsPulls());
        drawEconomySourceColumn(canvas, context, font, sBarLeft + colW * 2f, COLOR_EARLY, context.getString(R.string.stat_source_dailies), data.getDailiesPulls());

        RectF subsRect = new RectF(padH, 740f, padH + contentW, 948f);
        drawGlassCard(canvas, subsRect, 26f);

        textPaint.setColor(TEXT_MUTED);
        textPaint.setTextSize(21f);
        textPaint.setFakeBoldText(false);
        canvas.drawText(context.getString(R.string.stat_subs_purchased), padH + 32f, 788f, textPaint);

        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(context.getString(R.string.stat_subs_attendance), padH + contentW - 32f, 788f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);

        String subsStr = context.getResources().getQuantityString(R.plurals.stat_subs_plural, data.getTotalSubsPurchased(), data.getTotalSubsPurchased());
        String daysStr = context.getResources().getQuantityString(R.plurals.stat_days_plural, data.getTotalSubDays(), data.getTotalSubDays());

        textPaint.setColor(TEXT_PRIMARY);
        textPaint.setTextSize(32f);
        textPaint.setFakeBoldText(true);
        canvas.drawText(subsStr + " · " + daysStr, padH + 32f, 838f, textPaint);

        textPaint.setColor(COLOR_EARLY);
        textPaint.setTextSize(40f);
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.format(Locale.getDefault(), "%.1f%%", data.getSubAttendanceRate()), padH + contentW - 32f, 842f, textPaint);
        textPaint.setTextAlign(Paint.Align.LEFT);

        float subBarTop = 886f;
        float subBarH = 16f;
        RectF subTrack = new RectF(padH + 32f, subBarTop, padH + contentW - 32f, subBarTop + subBarH);
        canvas.drawRoundRect(subTrack, 8f, 8f, trackPaint);
        float fillPct = Math.max(0f, Math.min(100f, data.getSubAttendanceRate())) / 100f;
        if (fillPct > 0f) {
            RectF subFill = new RectF(subTrack.left, subBarTop, subTrack.left + sBarW * fillPct, subBarTop + subBarH);
            Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            fillPaint.setColor(COLOR_EARLY);
            canvas.drawRoundRect(subFill, 8f, 8f, fillPaint);
        }

        drawFooter(canvas, context, font, width, padH, contentW, 982f);

        return bitmap;
    }

    private static void drawEconomySourceColumn(
            Canvas canvas,
            Context context,
            Typeface font,
            float x,
            int dotColor,
            String label,
            int pulls
    ) {
        float y = 594f;
        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        dotPaint.setColor(dotColor);
        canvas.drawCircle(x + 8f, y - 6f, 7f, dotPaint);

        Paint textPaint = createTextPaint(font);
        textPaint.setColor(TEXT_MUTED);
        textPaint.setTextSize(20f);
        canvas.drawText(label, x + 24f, y, textPaint);

        textPaint.setColor(TEXT_PRIMARY);
        textPaint.setTextSize(28f);
        textPaint.setFakeBoldText(true);
        String val = context.getResources().getQuantityString(R.plurals.stat_pulls_plural, pulls, pulls);
        canvas.drawText(val, x + 24f, y + 40f, textPaint);
    }

    private static void drawBaseBackground(Canvas canvas, int width, int height, GameType gameType) {
        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bgPaint.setShader(new LinearGradient(0f, 0f, 0f, height, CARD_BG_TOP, CARD_BG_BOTTOM, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, width, height, bgPaint);

        int[] glowColors = getGameGlowColors(gameType);
        Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        int topAlpha = gameType == GameType.ZZZ ? 26 : 32;
        int topGlow = Color.argb(topAlpha, Color.red(glowColors[0]), Color.green(glowColors[0]), Color.blue(glowColors[0]));
        glowPaint.setShader(new RadialGradient(width * 0.9f, height * 0.08f, width * 0.65f, topGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, width, height, glowPaint);

        int bottomGlow = Color.argb(16, Color.red(glowColors[1]), Color.green(glowColors[1]), Color.blue(glowColors[1]));
        glowPaint.setShader(new RadialGradient(width * 0.1f, height * 0.92f, width * 0.65f, bottomGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP));
        canvas.drawRect(0f, 0f, width, height, glowPaint);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1.5f);
        borderPaint.setColor(OUTER_STROKE);
        canvas.drawRoundRect(new RectF(20f, 20f, width - 20f, height - 20f), 36f, 36f, borderPaint);
    }

    private static int[] getGameGlowColors(GameType gameType) {
        switch (gameType) {
            case HSR:
                return new int[]{Color.parseColor("#6366F1"), Color.parseColor("#8B5CF6")};
            case ZZZ:
                return new int[]{Color.parseColor("#F59E0B"), Color.parseColor("#64748B")};
            case HI3:
                return new int[]{Color.parseColor("#2563EB"), Color.parseColor("#06B6D4")};
            case GENSHIN:
            default:
                return new int[]{Color.parseColor("#3B82F6"), Color.parseColor("#1D4ED8")};
        }
    }

    private static void drawHeader(
            Canvas canvas,
            Context context,
            Typeface font,
            GameType gameType,
            float padH,
            float contentW,
            String pillText,
            LuckAssessment luck
    ) {
        float yTop = 58f;
        Bitmap gameIcon = BitmapFactory.decodeResource(context.getResources(), gameType.getCurrencyIconResId());
        float titleX = padH;
        if (gameIcon != null) {
            Bitmap scaled = Bitmap.createScaledBitmap(gameIcon, 44, 44, true);
            canvas.drawBitmap(scaled, padH, yTop + 4f, createBitmapPaint());
            recycleTempBitmaps(gameIcon, scaled);
            titleX += 58f;
        }

        Paint titlePaint = createTextPaint(font);
        titlePaint.setColor(TEXT_PRIMARY);
        titlePaint.setTextSize(42f);
        titlePaint.setFakeBoldText(true);
        String gameName = ellipsize(context.getString(gameType.getNameResId()), titlePaint, contentW - 300f);
        canvas.drawText(gameName, titleX, yTop + 42f, titlePaint);

        Paint pillPaint = createTextPaint(font);
        pillPaint.setTextSize(20f);
        pillPaint.setFakeBoldText(true);
        float pillPadH = 14f;
        float pillTextW = pillPaint.measureText(pillText);
        float pillTop = yTop + 62f;
        float pillBottom = pillTop + 34f;
        RectF pillRect = new RectF(padH, pillTop, padH + pillTextW + pillPadH * 2f, pillBottom);

        Paint pillBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        pillBg.setColor(Color.parseColor("#1E293B"));
        canvas.drawRoundRect(pillRect, 12f, 12f, pillBg);

        pillPaint.setColor(Color.parseColor("#CBD5E1"));
        canvas.drawText(pillText, pillRect.left + pillPadH, centerTextY(pillRect, pillPaint), pillPaint);

        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.getDefault()));
        Paint datePaint = createTextPaint(font);
        datePaint.setColor(TEXT_MUTED);
        datePaint.setTextSize(20f);
        canvas.drawText("·  " + dateStr, pillRect.right + 14f, centerTextY(pillRect, datePaint), datePaint);

        if (luck != null && luck.getOverallLuckTier() != LuckAssessment.LuckTier.NOT_ENOUGH_DATA) {
            int tierColor = resolveLuckTierColor(luck.getOverallLuckTier());
            String tierText = context.getString(resolveLuckTierString(luck.getOverallLuckTier()));
            Paint badgePaint = createTextPaint(font);
            badgePaint.setTextSize(21f);
            badgePaint.setFakeBoldText(true);
            float bw = badgePaint.measureText(tierText) + 32f;
            float bh = 42f;
            RectF badgeRect = new RectF(padH + contentW - bw, yTop + 10f, padH + contentW, yTop + 10f + bh);

            Paint bBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bBg.setColor(Color.argb(46, Color.red(tierColor), Color.green(tierColor), Color.blue(tierColor)));
            canvas.drawRoundRect(badgeRect, 14f, 14f, bBg);

            Paint bStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            bStroke.setStyle(Paint.Style.STROKE);
            bStroke.setStrokeWidth(1.5f);
            bStroke.setColor(Color.argb(115, Color.red(tierColor), Color.green(tierColor), Color.blue(tierColor)));
            canvas.drawRoundRect(badgeRect, 14f, 14f, bStroke);

            badgePaint.setColor(tierColor);
            badgePaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(tierText, badgeRect.centerX(), centerTextY(badgeRect, badgePaint), badgePaint);
        }
    }

    private static void drawPullsHeroRow(
            Canvas canvas,
            Context context,
            Typeface font,
            GameType gameType,
            PullsStatisticsData data,
            boolean showCurrency,
            String legendaryRank,
            String epicRank,
            float left,
            float totalW
    ) {
        float top = 196f;
        float cardH = 190f;
        float gap = 18f;
        float cardW = (totalW - 2f * gap) / 3f;
        Paint labelPaint = createTextPaint(font);
        labelPaint.setColor(TEXT_MUTED);
        labelPaint.setTextSize(20f);

        Paint valuePaint = createTextPaint(font);
        valuePaint.setTextSize(50f);
        valuePaint.setFakeBoldText(true);

        Paint subPaint = createTextPaint(font);
        subPaint.setTextSize(20f);

        RectF c1 = new RectF(left, top, left + cardW, top + cardH);
        drawGlassCard(canvas, c1, 24f);
        canvas.drawText(context.getString(R.string.stat_card_total_pulls), c1.left + 22f, c1.top + 42f, labelPaint);
        valuePaint.setColor(TEXT_PRIMARY);
        int totalPulls = data != null ? data.getTotalPulls() : 0;
        canvas.drawText(formatNumber(totalPulls), c1.left + 22f, c1.top + 106f, valuePaint);

        if (showCurrency) {
            Bitmap curIcon = BitmapFactory.decodeResource(context.getResources(), gameType.getCurrencyIconResId());
            float curX = c1.left + 22f;
            if (curIcon != null) {
                Bitmap scaled = Bitmap.createScaledBitmap(curIcon, 22, 22, true);
                canvas.drawBitmap(scaled, curX, c1.top + 132f, createBitmapPaint());
                recycleTempBitmaps(curIcon, scaled);
                curX += 30f;
            }
            subPaint.setColor(Color.parseColor("#CBD5E1"));
            long spent = data != null ? data.getCurrencySpent() : 0L;
            canvas.drawText(formatNumber(spent), curX, c1.top + 150f, subPaint);
        } else {
            subPaint.setColor(TEXT_MUTED);
            int c5 = data != null ? data.getFiveStarCount() : 0;
            int c4 = data != null ? data.getFourStarCount() : 0;
            canvas.drawText(context.getString(R.string.stat_share_rank_summary, legendaryRank, c5, epicRank, c4), c1.left + 22f, c1.top + 150f, subPaint);
        }

        float x2 = left + cardW + gap;
        RectF c2 = new RectF(x2, top, x2 + cardW, top + cardH);
        drawGlassCard(canvas, c2, 24f);
        canvas.drawText(context.getString(R.string.stat_avg_pity_rank_label, legendaryRank), c2.left + 22f, c2.top + 42f, labelPaint);

        int fiveCount = data != null ? data.getFiveStarCount() : 0;
        valuePaint.setColor(TEXT_PRIMARY);
        if (fiveCount > 0) {
            canvas.drawText(String.format(Locale.getDefault(), "%.1f", data.getAvgFiveStarPity()), c2.left + 22f, c2.top + 106f, valuePaint);
            subPaint.setColor(TEXT_MUTED);
            String sub2 = fiveCount >= 2
                    ? context.getString(R.string.stat_share_pity_min_max_short, data.getMinPity(), data.getMaxPity())
                    : "—";
            canvas.drawText(ellipsize(sub2, subPaint, cardW - 40f), c2.left + 22f, c2.top + 150f, subPaint);
        } else {
            canvas.drawText("—", c2.left + 22f, c2.top + 106f, valuePaint);
            subPaint.setColor(TEXT_MUTED);
            canvas.drawText("—", c2.left + 22f, c2.top + 150f, subPaint);
        }

        float x3 = x2 + cardW + gap;
        RectF c3 = new RectF(x3, top, x3 + cardW, top + cardH);
        drawGlassCard(canvas, c3, 24f);

        BannerInfo selectedInfo = (data != null && !data.getBannerFilter().isAll())
                ? gameType.getBannerInfo(data.getBannerFilter().getDbKey())
                : null;
        boolean supports5050 = (data == null || data.getBannerFilter().isAll())
                ? gameType.hasAnyFiftyFifty()
                : (selectedInfo != null && selectedInfo.hasFiftyFifty());

        valuePaint.setColor(TEXT_PRIMARY);
        if (supports5050 && data != null && data.hasFiftyFiftyData()) {
            canvas.drawText(context.getString(R.string.stat_winrate_5050_label), c3.left + 22f, c3.top + 42f, labelPaint);
            canvas.drawText(String.format(Locale.getDefault(), "%.1f%%", data.getWinRate5050()), c3.left + 22f, c3.top + 106f, valuePaint);
            subPaint.setColor(TEXT_MUTED);
            String wl = String.format(Locale.getDefault(), "%dW / %dL", data.getWin5050(), data.getLoss5050());
            int streak = data.getRecords() != null ? data.getRecords().getCurrentStreak5050() : 0;
            if (Math.abs(streak) >= 2) {
                String streakCode = streak > 0 ? streak + "W" : Math.abs(streak) + "L";
                String withStreak = context.getString(R.string.stat_winrate_counts_streak, wl, streakCode);
                if (subPaint.measureText(withStreak) <= cardW - 40f) {
                    wl = withStreak;
                }
            }
            canvas.drawText(ellipsize(wl, subPaint, cardW - 40f), c3.left + 22f, c3.top + 150f, subPaint);
        } else {
            canvas.drawText(context.getString(R.string.stat_total_rank_label, legendaryRank), c3.left + 22f, c3.top + 42f, labelPaint);
            canvas.drawText(String.valueOf(fiveCount), c3.left + 22f, c3.top + 106f, valuePaint);
            subPaint.setColor(TEXT_MUTED);
            String sub3 = fiveCount > 0
                    ? String.format(Locale.getDefault(), context.getString(R.string.stat_rank_freq_fmt), (float) totalPulls / fiveCount)
                    : "—";
            canvas.drawText(ellipsize(sub3, subPaint, cardW - 40f), c3.left + 22f, c3.top + 150f, subPaint);
        }
    }

    private static void drawHistogramCard(
            Canvas canvas,
            Context context,
            Typeface font,
            GameType gameType,
            PullsStatisticsData data,
            String legendaryRank,
            float left,
            float totalW
    ) {
        float top = 410f;
        float cardH = 270f;
        RectF cardRect = new RectF(left, top, left + totalW, top + cardH);
        drawGlassCard(canvas, cardRect, 26f);

        float innerPad = 28f;
        Paint titlePaint = createTextPaint(font);
        titlePaint.setColor(TEXT_PRIMARY);
        titlePaint.setTextSize(24f);
        titlePaint.setFakeBoldText(true);

        int fiveCount = data != null ? data.getFiveStarCount() : 0;
        Paint rightPaint = createTextPaint(font);
        rightPaint.setColor(TEXT_MUTED);
        rightPaint.setTextSize(20f);
        rightPaint.setTextAlign(Paint.Align.RIGHT);

        boolean showBannerFallback = (fiveCount <= 0 || data.getPityBuckets().isEmpty()) && data != null && data.getBannerFilter().isAll() && data.getBannerBreakdown().size() >= 2 && data.getTotalPulls() > 0;

        if (showBannerFallback) {
            canvas.drawText(context.getString(R.string.stat_section_banners_title), left + innerPad, top + 46f, titlePaint);
            String totalPullsText = context.getResources().getQuantityString(R.plurals.stat_pulls_plural, data.getTotalPulls(), data.getTotalPulls());
            canvas.drawText(totalPullsText, left + totalW - innerPad, top + 46f, rightPaint);
            drawBannerBreakdownInsideCard(canvas, context, font, gameType, data, left + innerPad, top + 82f, totalW - 2f * innerPad);
            return;
        }

        canvas.drawText(context.getString(R.string.stat_pity_distribution_title, legendaryRank), left + innerPad, top + 46f, titlePaint);
        String rightText = (data != null && data.getLuck().getPityLuckPercentile() != null)
                ? String.format(Locale.getDefault(), context.getString(R.string.stat_luck_luckier_than), data.getLuck().getPityLuckPercentile())
                : context.getString(R.string.stat_total_rank_label, legendaryRank) + ": " + fiveCount;
        canvas.drawText(rightText, left + totalW - innerPad, top + 46f, rightPaint);

        if (fiveCount <= 0 || data.getPityBuckets().isEmpty()) {
            Paint emptyPaint = createTextPaint(font);
            emptyPaint.setColor(TEXT_MUTED);
            emptyPaint.setTextSize(22f);
            emptyPaint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(context.getString(R.string.stat_share_no_drops, legendaryRank), cardRect.centerX(), cardRect.centerY() + 18f, emptyPaint);
            return;
        }

        List<PityBucket> buckets = data.getPityBuckets();
        int maxCount = 1;
        for (PityBucket b : buckets) {
            if (b.getCount() > maxCount) maxCount = b.getCount();
        }

        float chartLeft = left + innerPad;
        float chartRight = left + totalW - innerPad;
        float chartTop = top + 92f;
        float chartBottom = top + cardH - 48f;
        float chartH = chartBottom - chartTop;

        Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        gridPaint.setColor(Color.parseColor("#14FFFFFF"));
        gridPaint.setStrokeWidth(1.5f);
        canvas.drawLine(chartLeft, chartBottom, chartRight, chartBottom, gridPaint);
        canvas.drawLine(chartLeft, chartTop + chartH * 0.5f, chartRight, chartTop + chartH * 0.5f, gridPaint);

        int n = buckets.size();
        float slotW = (chartRight - chartLeft) / n;
        float barW = Math.min(72f, slotW * 0.54f);
        float[] radii = new float[]{10f, 10f, 10f, 10f, 0f, 0f, 0f, 0f};

        Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        pillPaint.setColor(Color.parseColor("#20FFFFFF"));
        Paint countPaint = createTextPaint(font);
        countPaint.setColor(TEXT_PRIMARY);
        countPaint.setTextSize(20f);
        countPaint.setFakeBoldText(true);
        countPaint.setTextAlign(Paint.Align.CENTER);

        Paint lblPaint = createTextPaint(font);
        lblPaint.setColor(TEXT_MUTED);
        lblPaint.setTextSize(19f);
        lblPaint.setTextAlign(Paint.Align.CENTER);

        Path path = new Path();
        RectF r = new RectF();

        for (int i = 0; i < n; i++) {
            PityBucket b = buckets.get(i);
            float cx = chartLeft + slotW * (i + 0.5f);
            float bl = cx - barW / 2f;
            float br = cx + barW / 2f;

            if (b.getCount() <= 0) {
                r.set(bl, chartBottom - 5f, br, chartBottom);
                canvas.drawRoundRect(r, 2.5f, 2.5f, pillPaint);
            } else {
                float bh = Math.max(14f, (b.getCount() / (float) maxCount) * chartH);
                float bt = chartBottom - bh;
                int c = getBucketColor(b.getTier());
                barPaint.setShader(new LinearGradient(0f, bt, 0f, chartBottom, c, Color.argb(95, Color.red(c), Color.green(c), Color.blue(c)), Shader.TileMode.CLAMP));
                path.reset();
                r.set(bl, bt, br, chartBottom);
                path.addRoundRect(r, radii, Path.Direction.CW);
                canvas.drawPath(path, barPaint);

                canvas.drawText(String.valueOf(b.getCount()), cx, bt - 10f, countPaint);
            }
            canvas.drawText(b.getLabel(), cx, chartBottom + 28f, lblPaint);
        }
    }

    private static void drawBannerBreakdownInsideCard(
            Canvas canvas,
            Context context,
            Typeface font,
            GameType gameType,
            PullsStatisticsData data,
            float left,
            float top,
            float width
    ) {
        List<Map.Entry<String, Integer>> entries = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : data.getBannerBreakdown().entrySet()) {
            if (entry.getValue() != null && entry.getValue() > 0) {
                entries.add(entry);
            }
        }
        entries.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        if (entries.isEmpty()) return;

        int[] palette = new int[]{
                Color.parseColor("#60A5FA"),
                Color.parseColor("#FBBF24"),
                Color.parseColor("#34D399"),
                Color.parseColor("#A78BFA"),
                Color.parseColor("#F87171"),
                Color.parseColor("#2DD4BF")
        };

        float barH = 22f;
        float barRadius = 11f;
        RectF barRect = new RectF(left, top, left + width, top + barH);
        Path clipPath = new Path();
        clipPath.addRoundRect(barRect, barRadius, barRadius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(clipPath);
        Paint segPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float gap = entries.size() > 1 ? 3f : 0f;
        float usableW = Math.max(1f, width - gap * (entries.size() - 1));
        int totalPulls = Math.max(1, data.getTotalPulls());
        float curX = left;
        for (int i = 0; i < entries.size(); i++) {
            int count = entries.get(i).getValue();
            float segW = (i == entries.size() - 1)
                    ? (left + width - curX)
                    : Math.max(4f, usableW * (count / (float) totalPulls));
            segPaint.setColor(palette[i % palette.length]);
            canvas.drawRect(curX, top, curX + segW, top + barH, segPaint);
            curX += segW + gap;
        }
        canvas.restore();

        float legendTop = top + barH + 28f;
        int maxItems = Math.min(6, entries.size());
        boolean twoCols = maxItems > 3;
        float colGap = 28f;
        float colW = twoCols ? (width - colGap) / 2f : width;
        float rowH = 38f;

        Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint labelPaint = createTextPaint(font);
        labelPaint.setColor(TEXT_PRIMARY);
        labelPaint.setTextSize(19f);

        Paint valPaint = createTextPaint(font);
        valPaint.setColor(TEXT_MUTED);
        valPaint.setTextSize(18f);
        valPaint.setTextAlign(Paint.Align.RIGHT);

        for (int i = 0; i < maxItems; i++) {
            Map.Entry<String, Integer> entry = entries.get(i);
            int col = twoCols ? (i % 2) : 0;
            int row = twoCols ? (i / 2) : i;
            float cx = left + col * (colW + colGap);
            float cy = legendTop + row * rowH;

            dotPaint.setColor(palette[i % palette.length]);
            canvas.drawCircle(cx + 6f, cy + 12f, 5.5f, dotPaint);

            String label = gameType.getBannerLabel(context, entry.getKey());
            float pct = (entry.getValue() * 100f) / totalPulls;
            String valText = String.format(Locale.getDefault(), "%d (%.1f%%)", entry.getValue(), pct);
            float valW = valPaint.measureText(valText) + 16f;

            canvas.drawText(ellipsize(label, labelPaint, colW - 22f - valW), cx + 20f, cy + 18f, labelPaint);
            canvas.drawText(valText, cx + colW, cy + 18f, valPaint);
        }
    }

    private static void drawRecentShowcase(
            Canvas canvas,
            Context context,
            Typeface font,
            GameType gameType,
            List<FiveStarDropItem> items,
            int totalFiveStars,
            String legendaryRank,
            Map<String, Bitmap> avatarMap,
            float left,
            float top,
            float totalW
    ) {
        Paint titlePaint = createTextPaint(font);
        titlePaint.setColor(TEXT_PRIMARY);
        titlePaint.setTextSize(25f);
        titlePaint.setFakeBoldText(true);
        canvas.drawText(context.getString(R.string.stat_recent_drops_title, legendaryRank), left + 4f, top + 24f, titlePaint);

        Paint totalPaint = createTextPaint(font);
        totalPaint.setColor(TEXT_MUTED);
        totalPaint.setTextSize(21f);
        totalPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(context.getString(R.string.stat_share_total_count, totalFiveStars), left + totalW - 4f, top + 24f, totalPaint);

        if (items.isEmpty()) {
            RectF emptyRect = new RectF(left, top + 46f, left + totalW, top + 160f);
            drawGlassCard(canvas, emptyRect, 20f);
            Paint ep = createTextPaint(font);
            ep.setColor(TEXT_MUTED);
            ep.setTextSize(22f);
            ep.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(context.getString(R.string.stat_share_no_drops, legendaryRank), emptyRect.centerX(), centerTextY(emptyRect, ep), ep);
            return;
        }

        float gap = 16f;
        float colW = (totalW - gap) / 2f;
        float rowH = 98f;
        float startY = top + 46f;

        Paint namePaint = createTextPaint(font);
        namePaint.setColor(TEXT_PRIMARY);
        namePaint.setTextSize(21f);
        namePaint.setFakeBoldText(true);

        Paint subPaint = createTextPaint(font);
        subPaint.setTextSize(17f);

        Paint pityPaint = createTextPaint(font);
        pityPaint.setTextSize(21f);
        pityPaint.setFakeBoldText(true);
        pityPaint.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < items.size(); i++) {
            FiveStarDropItem item = items.get(i);
            int row = i / 2;
            int col = i % 2;

            float x = left + col * (colW + gap);
            float y = startY + row * (rowH + gap);
            RectF cardRect = new RectF(x, y, x + colW, y + rowH);
            drawGlassCard(canvas, cardRect, 20f);

            String displayName = resolveDropName(context, item.getName(), item.getCatalogItem());
            drawAvatarCircle(canvas, font, avatarMap.get(avatarKey(item.getCatalogItem(), displayName)), displayName, x + 16f, y + 17f, 64f, COLOR_GOLD_RING, COLOR_SOFT, true);

            float pityW = 60f;
            float pityH = 44f;
            float pityRight = x + colW - 16f;
            RectF pityRect = new RectF(pityRight - pityW, y + (rowH - pityH) / 2f, pityRight, y + (rowH + pityH) / 2f);

            int tierColor = getPityTierColor(item.getPityTier());
            Paint pityBg = new Paint(Paint.ANTI_ALIAS_FLAG);
            pityBg.setColor(Color.argb(40, Color.red(tierColor), Color.green(tierColor), Color.blue(tierColor)));
            canvas.drawRoundRect(pityRect, 12f, 12f, pityBg);
            pityPaint.setColor(tierColor);
            canvas.drawText(String.valueOf(item.getPity()), pityRect.centerX(), centerTextY(pityRect, pityPaint), pityPaint);

            float textLeft = x + 94f;
            float maxTextW = pityRect.left - 12f - textLeft;
            canvas.drawText(ellipsize(displayName, namePaint, maxTextW), textLeft, y + 42f, namePaint);

            BannerInfo bannerInfo = gameType.getBannerInfo(item.getBannerType());
            boolean has5050 = bannerInfo != null && bannerInfo.hasFiftyFifty();
            PityStatus status = item.getPityStatus();
            if (has5050 && status != null && status != PityStatus.NONE) {
                if (status == PityStatus.WIN_50_50) {
                    subPaint.setColor(COLOR_EARLY);
                    canvas.drawText(context.getString(R.string.stat_status_win_5050), textLeft, y + 70f, subPaint);
                } else if (status == PityStatus.LOSS_50_50) {
                    subPaint.setColor(COLOR_HARD);
                    canvas.drawText(context.getString(R.string.stat_status_loss_5050), textLeft, y + 70f, subPaint);
                } else {
                    subPaint.setColor(COLOR_NORMAL);
                    canvas.drawText(context.getString(R.string.stat_status_guaranteed), textLeft, y + 70f, subPaint);
                }
            } else {
                subPaint.setColor(TEXT_MUTED);
                String shortBanner = RecentFiveStarAdapter.getShortBannerLabel(context, item.getBannerType());
                canvas.drawText(ellipsize(shortBanner, subPaint, maxTextW), textLeft, y + 70f, subPaint);
            }
        }
    }

    private static void drawRecordsStrip(
            Canvas canvas,
            Context context,
            Typeface font,
            CharacterRecords records,
            String epicRank,
            Map<String, Bitmap> avatarMap,
            float left,
            float top,
            float totalW,
            float stripH
    ) {
        if (records == null || records.getLuckiestFiveStar() == null) return;

        Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        divPaint.setColor(Color.parseColor("#14FFFFFF"));
        divPaint.setStrokeWidth(1.5f);
        canvas.drawLine(left, top, left + totalW, top, divPaint);

        Paint secLabelPaint = createTextPaint(font);
        secLabelPaint.setColor(TEXT_MUTED);
        secLabelPaint.setTextSize(18f);
        secLabelPaint.setFakeBoldText(true);
        canvas.drawText(context.getString(R.string.stat_share_records_label), left + 4f, top + 30f, secLabelPaint);

        float stripTop = top + 46f;
        RectF stripRect = new RectF(left, stripTop, left + totalW, stripTop + stripH);
        drawGlassCard(canvas, stripRect, 20f);

        FiveStarDropItem luckiest = records.getLuckiestFiveStar();
        FiveStarDropItem unluckiest = records.getUnluckiestFiveStar();
        boolean hasDistinctUnluckiest = unluckiest != null && (unluckiest.getPity() != luckiest.getPity() || !TextUtils.equals(unluckiest.getName(), luckiest.getName()));
        boolean hasRight = hasDistinctUnluckiest || records.getMostFrequentFourStar() != null || records.getBestWinStreak5050() >= 2;

        float halfW = hasRight ? totalW / 2f : totalW;
        float avatarSize = 44f;
        float avatarTop = stripTop + (stripH - avatarSize) / 2f;

        String luckName = resolveDropName(context, luckiest.getName(), luckiest.getCatalogItem());
        drawAvatarCircle(canvas, font, avatarMap.get(avatarKey(luckiest.getCatalogItem(), luckName)), luckName, left + 18f, avatarTop, avatarSize, COLOR_GOLD_RING, COLOR_SOFT, true);

        Paint lblPaint = createTextPaint(font);
        lblPaint.setColor(TEXT_MUTED);
        lblPaint.setTextSize(16f);
        canvas.drawText(context.getString(R.string.stat_record_luckiest), left + 76f, stripTop + 34f, lblPaint);

        Paint namePaint = createTextPaint(font);
        namePaint.setColor(TEXT_PRIMARY);
        namePaint.setTextSize(20f);
        namePaint.setFakeBoldText(true);
        String luckPulls = context.getResources().getQuantityString(R.plurals.stat_pulls_plural, luckiest.getPity(), luckiest.getPity());
        Paint valPaint = createTextPaint(font);
        valPaint.setColor(COLOR_EARLY);
        valPaint.setTextSize(18f);
        valPaint.setFakeBoldText(true);
        valPaint.setTextAlign(Paint.Align.RIGHT);

        float rightValSpace = valPaint.measureText(luckPulls) + 28f;
        canvas.drawText(ellipsize(luckName, namePaint, halfW - 76f - rightValSpace), left + 76f, stripTop + 66f, namePaint);
        canvas.drawText(luckPulls, left + halfW - 18f, stripTop + 56f, valPaint);

        if (!hasRight) return;

        float midX = left + halfW;
        canvas.drawLine(midX, stripTop + 16f, midX, stripTop + stripH - 16f, divPaint);

        if (hasDistinctUnluckiest) {
            String unluckName = resolveDropName(context, unluckiest.getName(), unluckiest.getCatalogItem());
            drawAvatarCircle(canvas, font, avatarMap.get(avatarKey(unluckiest.getCatalogItem(), unluckName)), unluckName, midX + 18f, avatarTop, avatarSize, COLOR_GOLD_RING, COLOR_SOFT, true);
            canvas.drawText(context.getString(R.string.stat_record_unluckiest), midX + 76f, stripTop + 34f, lblPaint);
            String unluckPulls = context.getResources().getQuantityString(R.plurals.stat_pulls_plural, unluckiest.getPity(), unluckiest.getPity());
            valPaint.setColor(COLOR_HARD);
            float uSpace = valPaint.measureText(unluckPulls) + 28f;
            canvas.drawText(ellipsize(unluckName, namePaint, halfW - 76f - uSpace), midX + 76f, stripTop + 66f, namePaint);
            canvas.drawText(unluckPulls, midX + halfW - 18f, stripTop + 56f, valPaint);
        } else if (records.getMostFrequentFourStar() != null) {
            CharacterRecords.FrequentItem fav4 = records.getMostFrequentFourStar();
            String favName = resolveDropName(context, fav4.getName(), fav4.getCatalogItem());
            drawAvatarCircle(canvas, font, avatarMap.get(avatarKey(fav4.getCatalogItem(), favName)), favName, midX + 18f, avatarTop, avatarSize, COLOR_PURPLE_RING, COLOR_PURPLE_TEXT, false);
            canvas.drawText(context.getString(R.string.stat_record_most_freq_4, epicRank), midX + 76f, stripTop + 34f, lblPaint);
            String badge = context.getString(R.string.stat_record_count_badge, fav4.getCount());
            valPaint.setColor(COLOR_PURPLE_TEXT);
            float fSpace = valPaint.measureText(badge) + 28f;
            canvas.drawText(ellipsize(favName, namePaint, halfW - 76f - fSpace), midX + 76f, stripTop + 66f, namePaint);
            canvas.drawText(badge, midX + halfW - 18f, stripTop + 56f, valPaint);
        } else {
            canvas.drawText(context.getString(R.string.stat_record_best_streak_label), midX + 22f, stripTop + 36f, lblPaint);
            valPaint.setTextAlign(Paint.Align.LEFT);
            valPaint.setColor(COLOR_EARLY);
            valPaint.setTextSize(22f);
            canvas.drawText(context.getResources().getQuantityString(R.plurals.stat_streak_wins_plural, records.getBestWinStreak5050(), records.getBestWinStreak5050()), midX + 22f, stripTop + 68f, valPaint);
        }
    }

    private static void drawFooter(Canvas canvas, Context context, Typeface font, int width, float padH, float contentW, float top) {
        Paint divPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        divPaint.setColor(GLASS_STROKE);
        divPaint.setStrokeWidth(1.5f);
        canvas.drawLine(padH, top, padH + contentW, top, divPaint);

        float cy = top + 34f;
        Bitmap logo = BitmapFactory.decodeResource(context.getResources(), R.drawable.icon_app_logo);
        float textX = padH;
        if (logo != null) {
            Bitmap scaled = Bitmap.createScaledBitmap(logo, 34, 34, true);
            int save = canvas.save();
            Path clip = new Path();
            clip.addRoundRect(new RectF(padH, cy - 17f, padH + 34f, cy + 17f), 8f, 8f, Path.Direction.CW);
            canvas.clipPath(clip);
            canvas.drawBitmap(scaled, padH, cy - 17f, createBitmapPaint());
            canvas.restoreToCount(save);
            recycleTempBitmaps(logo, scaled);
            textX += 46f;
        }

        Paint brandPaint = createTextPaint(font);
        brandPaint.setColor(TEXT_PRIMARY);
        brandPaint.setTextSize(24f);
        brandPaint.setFakeBoldText(true);
        Paint.FontMetrics fm = brandPaint.getFontMetrics();
        canvas.drawText("GachaPoint", textX, cy - (fm.ascent + fm.descent) / 2f, brandPaint);

        Paint subPaint = createTextPaint(font);
        subPaint.setColor(TEXT_MUTED);
        subPaint.setTextSize(18f);
        subPaint.setTextAlign(Paint.Align.RIGHT);
        Paint.FontMetrics sfm = subPaint.getFontMetrics();
        canvas.drawText(context.getString(R.string.stat_share_subtitle), width - padH, cy - (sfm.ascent + sfm.descent) / 2f, subPaint);
    }

    private static Map<String, Bitmap> loadAvatarsForPullsCard(
            Context appContext,
            List<FiveStarDropItem> showcaseItems,
            CharacterRecords records
    ) {
        Map<String, Bitmap> result = new HashMap<>();
        List<CatalogItem> toLoad = new ArrayList<>();
        List<String> keys = new ArrayList<>();

        for (FiveStarDropItem item : showcaseItems) {
            String key = avatarKey(item.getCatalogItem(), item.getName());
            if (item.getCatalogItem() != null && !keys.contains(key)) {
                keys.add(key);
                toLoad.add(item.getCatalogItem());
            }
        }
        if (records != null) {
            if (records.getLuckiestFiveStar() != null && records.getLuckiestFiveStar().getCatalogItem() != null) {
                String k = avatarKey(records.getLuckiestFiveStar().getCatalogItem(), records.getLuckiestFiveStar().getName());
                if (!keys.contains(k)) {
                    keys.add(k);
                    toLoad.add(records.getLuckiestFiveStar().getCatalogItem());
                }
            }
            if (records.getUnluckiestFiveStar() != null && records.getUnluckiestFiveStar().getCatalogItem() != null) {
                String k = avatarKey(records.getUnluckiestFiveStar().getCatalogItem(), records.getUnluckiestFiveStar().getName());
                if (!keys.contains(k)) {
                    keys.add(k);
                    toLoad.add(records.getUnluckiestFiveStar().getCatalogItem());
                }
            }
            if (records.getMostFrequentFourStar() != null && records.getMostFrequentFourStar().getCatalogItem() != null) {
                String k = avatarKey(records.getMostFrequentFourStar().getCatalogItem(), records.getMostFrequentFourStar().getName());
                if (!keys.contains(k)) {
                    keys.add(k);
                    toLoad.add(records.getMostFrequentFourStar().getCatalogItem());
                }
            }
        }

        for (int i = 0; i < toLoad.size(); i++) {
            CatalogItem item = toLoad.get(i);
            String url = item.getIconUrl();
            if (url == null || url.trim().isEmpty()) continue;
            Bitmap bmp = loadSingleAvatarOfflineSafe(appContext, url.trim());
            if (bmp != null) {
                result.put(keys.get(i), bmp);
            }
        }
        return result;
    }

    private static Bitmap loadSingleAvatarOfflineSafe(Context appContext, String url) {
        try {
            return Glide.with(appContext)
                    .asBitmap()
                    .load(url)
                    .onlyRetrieveFromCache(true)
                    .circleCrop()
                    .submit(128, 128)
                    .get();
        } catch (Exception ignored) {}

        try {
            return Glide.with(appContext)
                    .asBitmap()
                    .load(url)
                    .circleCrop()
                    .submit(128, 128)
                    .get(600, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {}

        return null;
    }

    private static void drawAvatarCircle(
            Canvas canvas,
            Typeface font,
            Bitmap avatar,
            String displayName,
            float left,
            float top,
            float size,
            int ringColor,
            int letterColor,
            boolean isGold
    ) {
        float r = size / 2f;
        float cx = left + r;
        float cy = top + r;
        RectF dst = new RectF(left, top, left + size, top + size);

        if (avatar != null && !avatar.isRecycled()) {
            canvas.drawBitmap(avatar, null, dst, createBitmapPaint());
        } else {
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            int c1 = isGold ? Color.parseColor("#3B2D14") : Color.parseColor("#2B1A3D");
            int c2 = isGold ? Color.parseColor("#1E1810") : Color.parseColor("#181224");
            bg.setShader(new LinearGradient(left, top, left + size, top + size, c1, c2, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, bg);

            String letter = (displayName != null && !displayName.trim().isEmpty())
                    ? String.valueOf(displayName.trim().charAt(0)).toUpperCase(Locale.ROOT)
                    : "•";
            Paint lp = createTextPaint(font);
            lp.setColor(letterColor);
            lp.setTextSize(size * 0.42f);
            lp.setFakeBoldText(true);
            lp.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(letter, cx, centerTextY(dst, lp), lp);
        }

        Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(2f);
        ringPaint.setColor(ringColor);
        canvas.drawCircle(cx, cy, r - 1f, ringPaint);
    }

    private static String avatarKey(CatalogItem item, String fallbackName) {
        if (item != null) return item.getName();
        return fallbackName != null ? fallbackName : "";
    }

    private static String resolveDropName(Context context, String fallback, CatalogItem item) {
        if (item != null && !item.getName(context).isEmpty()) {
            return item.getName(context);
        }
        return fallback != null ? fallback : "";
    }

    private static void drawGlassCard(Canvas canvas, RectF rect, float radius) {
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(GLASS_BG);
        canvas.drawRoundRect(rect, radius, radius, bg);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.5f);
        stroke.setColor(GLASS_STROKE);
        canvas.drawRoundRect(rect, radius, radius, stroke);
    }

    private static Paint createTextPaint(Typeface font) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        if (font != null) p.setTypeface(font);
        return p;
    }

    private static Paint createBitmapPaint() {
        return new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    }

    private static void recycleTempBitmaps(@NonNull Bitmap src, @NonNull Bitmap scaled) {
        if (scaled != src) {
            scaled.recycle();
        }
        src.recycle();
    }

    private static Typeface loadFont(Context context) {
        try {
            return ResourcesCompat.getFont(context, R.font.genshin_font);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String ellipsize(String text, Paint paint, float maxWidth) {
        if (text == null) return "";
        TextPaint tp = new TextPaint(paint);
        return TextUtils.ellipsize(text, tp, Math.max(20f, maxWidth), TextUtils.TruncateAt.END).toString();
    }

    private static float centerTextY(RectF rect, Paint paint) {
        Paint.FontMetrics fm = paint.getFontMetrics();
        return rect.centerY() - (fm.ascent + fm.descent) / 2f;
    }

    private static String formatNumber(long value) {
        return String.format(Locale.getDefault(), "%,d", value).replace(',', ' ');
    }

    private static int getBucketColor(PityBucket.Tier tier) {
        switch (tier) {
            case EARLY:
                return COLOR_EARLY;
            case SOFT_PITY:
                return COLOR_SOFT;
            case HARD_PITY:
                return COLOR_HARD;
            case NORMAL:
            default:
                return COLOR_NORMAL;
        }
    }

    private static int getPityTierColor(FiveStarDropItem.PityTier tier) {
        switch (tier) {
            case EARLY:
                return COLOR_EARLY;
            case LATE:
                return COLOR_HARD;
            case NORMAL:
            default:
                return COLOR_SOFT;
        }
    }

    private static int resolveLuckTierColor(LuckAssessment.LuckTier tier) {
        if (tier == null) return COLOR_NORMAL;
        switch (tier) {
            case GODLIKE:
            case LUCKY:
                return COLOR_EARLY;
            case UNLUCKY:
            case CURSED:
                return COLOR_HARD;
            case AVERAGE:
            default:
                return COLOR_NORMAL;
        }
    }

    private static int resolveLuckTierString(LuckAssessment.LuckTier tier) {
        switch (tier) {
            case GODLIKE:
                return R.string.stat_luck_tier_godlike;
            case LUCKY:
                return R.string.stat_luck_tier_lucky;
            case UNLUCKY:
                return R.string.stat_luck_tier_unlucky;
            case CURSED:
                return R.string.stat_luck_tier_cursed;
            case AVERAGE:
            default:
                return R.string.stat_luck_tier_average;
        }
    }
}
