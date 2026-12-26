package ru.menshovanton.gachapoint.ui.fragment.journal.adapter;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.MotionEvent;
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
import com.google.android.material.shape.ShapeAppearanceModel;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import ru.menshovanton.gachapoint.R;
import ru.menshovanton.gachapoint.data.db.AppDatabase;
import ru.menshovanton.gachapoint.domain.enums.GameType;
import ru.menshovanton.gachapoint.domain.enums.PityStatus;
import ru.menshovanton.gachapoint.domain.enums.RareType;
import ru.menshovanton.gachapoint.domain.models.Pull;
import ru.menshovanton.gachapoint.ui.common.AvatarImageLoader;

public class PullsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public interface PullMetadataProvider {
        @Nullable
        String getPatchForDate(@NonNull GameType gameType, @NonNull String dateIso);

        @Nullable
        String getItemIconUrl(@NonNull GameType gameType, @NonNull String itemName);
    }

    public static final int VIEW_TYPE_HEADER = 0;
    public static final int VIEW_TYPE_COMMON = 1;
    public static final int VIEW_TYPE_RARE = 2;

    private static final String PAYLOAD_SELECTION = "payload_selection";
    private static final DateTimeFormatter DB_FORMATTER = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter DISPLAY_FORMATTER = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final ExecutorService DIFF_EXECUTOR = Executors.newSingleThreadExecutor();

    private OnItemClickListener listener;
    private OnItemLongClickListener longClickListener;
    private OnSelectionChangedListener selectionChangedListener;
    private OnStartDragListener dragListener;
    @Nullable
    private PullMetadataProvider metadataProvider;

    private boolean isSelectionMode = false;
    private final Set<Integer> selectedPullIds = new HashSet<>();
    private final List<ListItem> items = new ArrayList<>();
    private GameType currentGameType = GameType.GENSHIN;
    private final AtomicInteger submitGeneration = new AtomicInteger(0);
    private final Map<String, String> formattedDateCache = new ConcurrentHashMap<>();
    private final Map<String, String> patchCache = new ConcurrentHashMap<>();
    private volatile Locale cachedLocale = Locale.getDefault();
    private volatile GameType cachedPatchGameType = GameType.GENSHIN;
    private ShapeAppearanceModel shapeSingle;
    private ShapeAppearanceModel shapeTop;
    private ShapeAppearanceModel shapeMiddle;
    private ShapeAppearanceModel shapeBottom;

    private static class ListItem {
        final int viewType;
        final String headerKey;
        final String headerTitle;
        final boolean isFirstHeader;
        final Pull pull;
        final RareType rareType;
        boolean isFirstInGroup;
        boolean isLastInGroup;

        ListItem(String headerKey, String headerTitle, boolean isFirstHeader) {
            this.viewType = VIEW_TYPE_HEADER;
            this.headerKey = headerKey;
            this.headerTitle = headerTitle;
            this.isFirstHeader = isFirstHeader;
            this.pull = null;
            this.rareType = RareType.COMMON;
        }

        ListItem(Pull pull, RareType rareType) {
            this.viewType = (rareType == RareType.LEGENDARY || rareType == RareType.EPIC)
                    ? VIEW_TYPE_RARE
                    : VIEW_TYPE_COMMON;
            this.headerKey = null;
            this.headerTitle = null;
            this.isFirstHeader = false;
            this.pull = pull;
            this.rareType = rareType;
        }
    }

    public interface OnItemClickListener {
        void onItemClick(Pull pull);
    }

    public interface OnItemLongClickListener {
        void onItemLongClick(Pull pull);
    }

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int selectedCount);
    }

    public interface OnStartDragListener {
        void onStartDrag(RecyclerView.ViewHolder viewHolder);
    }

    public PullsAdapter(@NonNull Context context) {
    }

    public void setMetadataProvider(@Nullable PullMetadataProvider metadataProvider) {
        this.metadataProvider = metadataProvider;
        patchCache.clear();
    }

    @SuppressLint("NotifyDataSetChanged")
    public void setCurrentGameType(GameType gameType) {
        if (gameType != null && this.currentGameType != gameType) {
            this.currentGameType = gameType;
            cachedPatchGameType = gameType;
            patchCache.clear();
            notifyDataSetChanged();
        }
    }

    public void setOnItemClickListener(OnItemClickListener listener) {
        this.listener = listener;
    }

    public void setOnItemLongClickListener(OnItemLongClickListener longClickListener) {
        this.longClickListener = longClickListener;
    }

    public void setOnSelectionChangedListener(OnSelectionChangedListener selectionChangedListener) {
        this.selectionChangedListener = selectionChangedListener;
    }

    public void setOnStartDragListener(OnStartDragListener dragListener) {
        this.dragListener = dragListener;
    }

    public void submitList(List<Pull> newPulls) {
        submitList(newPulls, null);
    }

    public void submitList(List<Pull> newPulls, Runnable commitCallback) {
        final int generation = submitGeneration.incrementAndGet();
        if (newPulls == null) {
            int count = items.size();
            items.clear();
            notifyItemRangeRemoved(0, count);
            if (commitCallback != null) commitCallback.run();
            return;
        }

        final List<Pull> pullsSnapshot = new ArrayList<>(newPulls);
        final List<ListItem> oldItemsSnapshot = new ArrayList<>(items);
        final GameType gameTypeSnapshot = currentGameType;
        final PullMetadataProvider providerSnapshot = metadataProvider;

        DIFF_EXECUTOR.execute(() -> {
            if (submitGeneration.get() != generation) {
                return;
            }

            List<ListItem> newItems = buildGroupedItems(pullsSnapshot, gameTypeSnapshot, providerSnapshot);
            if (submitGeneration.get() != generation) {
                return;
            }

            DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return oldItemsSnapshot.size();
                }

                @Override
                public int getNewListSize() {
                    return newItems.size();
                }

                @Override
                public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
                    ListItem oldItem = oldItemsSnapshot.get(oldItemPosition);
                    ListItem newItem = newItems.get(newItemPosition);
                    if (oldItem.viewType != newItem.viewType) {
                        return false;
                    }
                    if (oldItem.viewType == VIEW_TYPE_HEADER) {
                        return Objects.equals(oldItem.headerKey, newItem.headerKey);
                    }
                    return oldItem.pull != null && newItem.pull != null
                            && oldItem.pull.getId() == newItem.pull.getId();
                }

                @Override
                public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
                    ListItem oldItem = oldItemsSnapshot.get(oldItemPosition);
                    ListItem newItem = newItems.get(newItemPosition);
                    if (oldItem.viewType == VIEW_TYPE_HEADER) {
                        return oldItem.isFirstHeader == newItem.isFirstHeader
                                && Objects.equals(oldItem.headerTitle, newItem.headerTitle);
                    }
                    Pull oldPull = oldItem.pull;
                    Pull newPull = newItem.pull;
                    if (oldPull == null || newPull == null) {
                        return false;
                    }
                    return oldItem.rareType == newItem.rareType
                            && oldItem.isFirstInGroup == newItem.isFirstInGroup
                            && oldItem.isLastInGroup == newItem.isLastInGroup
                            && oldPull.getPityNumber() == newPull.getPityNumber()
                            && oldPull.getPity4StarNumber() == newPull.getPity4StarNumber()
                            && Objects.equals(oldPull.getPityStatus(), newPull.getPityStatus())
                            && Objects.equals(oldPull.getDropRare(), newPull.getDropRare())
                            && Objects.equals(oldPull.getDropType(), newPull.getDropType())
                            && Objects.equals(oldPull.getDateTime(), newPull.getDateTime());
                }
            });

            if (submitGeneration.get() != generation) {
                return;
            }

            AppDatabase.postToMain(() -> {
                if (submitGeneration.get() != generation) {
                    return;
                }
                items.clear();
                items.addAll(newItems);
                diffResult.dispatchUpdatesTo(this);
                if (commitCallback != null) {
                    commitCallback.run();
                }
            });
        });
    }

    private void ensureCachesValid(@NonNull GameType gameType) {
        Locale currentLocale = Locale.getDefault();
        if (!Objects.equals(cachedLocale, currentLocale)) {
            cachedLocale = currentLocale;
            formattedDateCache.clear();
            patchCache.clear();
        }
        if (cachedPatchGameType != gameType) {
            cachedPatchGameType = gameType;
            patchCache.clear();
        }
    }

    private List<ListItem> buildGroupedItems(
            @NonNull List<Pull> pulls,
            @NonNull GameType gameType,
            @Nullable PullMetadataProvider provider
    ) {
        ensureCachesValid(gameType);
        List<ListItem> result = new ArrayList<>();
        Map<String, Integer> headerOccurrences = new HashMap<>();
        String lastGroupSignature = null;

        for (Pull pull : pulls) {
            if (pull == null) continue;
            String rawDate = pull.getDateTime() != null ? pull.getDateTime().trim() : "";
            String formattedDate = formatDisplayDate(rawDate);
            String cleanPatch = "";
            if (!rawDate.isEmpty() && provider != null) {
                String cachedPatch = patchCache.get(rawDate);
                if (cachedPatch != null) {
                    cleanPatch = cachedPatch;
                } else {
                    String patch = provider.getPatchForDate(gameType, rawDate);
                    if (patch != null) {
                        cleanPatch = patch.trim();
                        patchCache.put(rawDate, cleanPatch);
                    }
                }
            }
            String groupSignature = formattedDate + "|" + cleanPatch;

            if (!groupSignature.equals(lastGroupSignature)) {
                lastGroupSignature = groupSignature;
                Integer prevOccurrence = headerOccurrences.get(groupSignature);
                int occurrence = prevOccurrence != null ? prevOccurrence : 0;
                headerOccurrences.put(groupSignature, occurrence + 1);
                String headerKey = groupSignature + "#" + occurrence;
                String headerTitle;
                if (!formattedDate.isEmpty() && !cleanPatch.isEmpty()) {
                    headerTitle = formattedDate + " · " + cleanPatch;
                } else if (!formattedDate.isEmpty()) {
                    headerTitle = formattedDate;
                } else {
                    headerTitle = cleanPatch;
                }
                if (!headerTitle.isEmpty()) {
                    result.add(new ListItem(headerKey, headerTitle, result.isEmpty()));
                }
            }

            RareType rareType = RareType.from(pull.getDropRare(), gameType);
            result.add(new ListItem(pull, rareType));
        }

        for (int i = 0; i < result.size(); i++) {
            ListItem item = result.get(i);
            if (item.viewType == VIEW_TYPE_COMMON) {
                item.isFirstInGroup = (i == 0 || result.get(i - 1).viewType != VIEW_TYPE_COMMON);
                item.isLastInGroup = (i == result.size() - 1 || result.get(i + 1).viewType != VIEW_TYPE_COMMON);
            }
        }

        return result;
    }

    private String formatDisplayDate(String rawDate) {
        if (rawDate == null || rawDate.isEmpty()) {
            return "";
        }
        String cached = formattedDateCache.get(rawDate);
        if (cached != null) {
            return cached;
        }
        String formatted;
        try {
            LocalDate parsedDate = LocalDate.parse(rawDate, DB_FORMATTER);
            formatted = parsedDate.format(DISPLAY_FORMATTER);
        } catch (Exception e) {
            formatted = rawDate;
        }
        formattedDateCache.put(rawDate, formatted);
        return formatted;
    }

    @Override
    public int getItemViewType(int position) {
        if (position >= 0 && position < items.size()) {
            return items.get(position).viewType;
        }
        return VIEW_TYPE_COMMON;
    }

    public Pull getItem(int position) {
        if (position >= 0 && position < items.size()) {
            return items.get(position).pull;
        }
        return null;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public int getPullsCount() {
        int count = 0;
        for (ListItem item : items) {
            if (item.viewType != VIEW_TYPE_HEADER && item.pull != null) {
                count++;
            }
        }
        return count;
    }

    public List<Pull> getCurrentPullsList() {
        List<Pull> pulls = new ArrayList<>();
        for (ListItem item : items) {
            if (item.viewType != VIEW_TYPE_HEADER && item.pull != null) {
                pulls.add(item.pull);
            }
        }
        return pulls;
    }

    public void onItemMove(int fromPosition, int toPosition) {
        if (fromPosition < 0 || toPosition < 0 || fromPosition >= items.size() || toPosition >= items.size()) {
            return;
        }
        submitGeneration.incrementAndGet();
        if (fromPosition < toPosition) {
            for (int i = fromPosition; i < toPosition; i++) {
                Collections.swap(items, i, i + 1);
            }
        } else {
            for (int i = fromPosition; i > toPosition; i--) {
                Collections.swap(items, i, i - 1);
            }
        }
        notifyItemMoved(fromPosition, toPosition);
    }

    public boolean isSelectionMode() {
        return isSelectionMode;
    }

    public Set<Integer> getSelectedPullIds() {
        return new HashSet<>(selectedPullIds);
    }

    public void startSelection(Pull initialPull) {
        isSelectionMode = true;
        selectedPullIds.clear();
        if (initialPull != null) {
            selectedPullIds.add(initialPull.getId());
        }
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_SELECTION);
        notifySelectionChanged();
    }

    public void toggleSelection(int pullId) {
        if (selectedPullIds.contains(pullId)) {
            selectedPullIds.remove(pullId);
        } else {
            selectedPullIds.add(pullId);
        }

        if (selectedPullIds.isEmpty()) {
            clearSelection();
            return;
        }

        int position = findPositionByPullId(pullId);
        if (position != -1) {
            notifyItemChanged(position, PAYLOAD_SELECTION);
        } else {
            notifyItemRangeChanged(0, getItemCount(), PAYLOAD_SELECTION);
        }
        notifySelectionChanged();
    }

    public void selectAll() {
        selectedPullIds.clear();
        for (ListItem item : items) {
            if (item.viewType != VIEW_TYPE_HEADER && item.pull != null) {
                selectedPullIds.add(item.pull.getId());
            }
        }
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_SELECTION);
        notifySelectionChanged();
    }

    public void clearSelection() {
        isSelectionMode = false;
        selectedPullIds.clear();
        notifyItemRangeChanged(0, getItemCount(), PAYLOAD_SELECTION);
        notifySelectionChanged();
    }

    private int findPositionByPullId(int pullId) {
        for (int i = 0; i < items.size(); i++) {
            ListItem item = items.get(i);
            if (item.viewType != VIEW_TYPE_HEADER && item.pull != null && item.pull.getId() == pullId) {
                return i;
            }
        }
        return -1;
    }

    private void notifySelectionChanged() {
        if (selectionChangedListener != null) {
            selectionChangedListener.onSelectionChanged(selectedPullIds.size());
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_HEADER) {
            View view = inflater.inflate(R.layout.item_pull_date_header, parent, false);
            return new HeaderViewHolder(view);
        }
        if (viewType == VIEW_TYPE_COMMON) {
            View view = inflater.inflate(R.layout.item_pull_common, parent, false);
            return new CommonPullViewHolder(view, this);
        }
        View view = inflater.inflate(R.layout.item_pull, parent, false);
        return new RarePullViewHolder(view, this);
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position, @NonNull List<Object> payloads) {
        if (!payloads.isEmpty() && payloads.contains(PAYLOAD_SELECTION) && payloads.size() == 1) {
            int pos = holder.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) {
                Pull pull = getItem(pos);
                if (pull != null) {
                    if (holder instanceof RarePullViewHolder) {
                        applyRareSelectionAndStyling((RarePullViewHolder) holder, pull, holder.itemView.getContext());
                        return;
                    } else if (holder instanceof CommonPullViewHolder) {
                        applyCommonSelectionAndStyling((CommonPullViewHolder) holder, pull, holder.itemView.getContext());
                        return;
                    }
                }
            }
        }
        onBindViewHolder(holder, position);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        holder.itemView.setAlpha(1f);
        holder.itemView.setTranslationX(0f);
        holder.itemView.setTranslationY(0f);
        holder.itemView.setScaleX(1f);
        holder.itemView.setScaleY(1f);
        ListItem item = items.get(position);
        if (holder instanceof HeaderViewHolder) {
            HeaderViewHolder headerHolder = (HeaderViewHolder) holder;
            headerHolder.tvHeader.setText(item.headerTitle);
            float density = headerHolder.itemView.getResources().getDisplayMetrics().density;
            int topPx = Math.round((item.isFirstHeader ? 8f : 16f) * density);
            int bottomPx = Math.round(6f * density);
            int horizPx = Math.round(4f * density);
            headerHolder.rootView.setPadding(horizPx, topPx, horizPx, bottomPx);
            return;
        }

        Pull pull = item.pull;
        if (pull == null) return;
        Context context = holder.itemView.getContext();

        if (holder instanceof CommonPullViewHolder) {
            CommonPullViewHolder commonHolder = (CommonPullViewHolder) holder;
            commonHolder.dropRare.setText(pull.getDropRare());
            commonHolder.dropType.setText(pull.getDropType());
            commonHolder.tvPityBadge.setText(String.valueOf(pull.getPityNumber()));

            ensureCommonShapes(commonHolder.cardView, context);
            ShapeAppearanceModel shape;
            if (item.isFirstInGroup && item.isLastInGroup) {
                shape = shapeSingle;
            } else if (item.isFirstInGroup) {
                shape = shapeTop;
            } else if (item.isLastInGroup) {
                shape = shapeBottom;
            } else {
                shape = shapeMiddle;
            }
            commonHolder.cardView.setShapeAppearanceModel(shape);
            commonHolder.divider.setVisibility(item.isLastInGroup ? View.GONE : View.VISIBLE);

            applyCommonSelectionAndStyling(commonHolder, pull, context);
        } else if (holder instanceof RarePullViewHolder) {
            RarePullViewHolder rareHolder = (RarePullViewHolder) holder;
            rareHolder.dropRare.setText(pull.getDropRare());
            rareHolder.dropType.setText(pull.getDropType());

            RareType rare = item.rareType;
            String name = pull.getDropType() != null ? pull.getDropType().trim() : "";
            String letter = !name.isEmpty() ? String.valueOf(name.charAt(0)).toUpperCase(Locale.ROOT) : "•";
            rareHolder.tvAvatarLetter.setText(letter);

            if (rare == RareType.LEGENDARY) {
                rareHolder.cardAvatar.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_gold_bg)));
                rareHolder.cardAvatar.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.rare_legendary)));
                rareHolder.tvAvatarLetter.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            } else {
                rareHolder.cardAvatar.setCardBackgroundColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.badge_purple_bg)));
                rareHolder.cardAvatar.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.rare_epic)));
                rareHolder.tvAvatarLetter.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
            }

            String iconUrl = (rare != RareType.COMMON && metadataProvider != null)
                    ? metadataProvider.getItemIconUrl(currentGameType, name)
                    : null;
            AvatarImageLoader.loadAvatar(context, iconUrl, name, rareHolder.ivPullAvatar, rareHolder.tvAvatarLetter);

            applyRareSelectionAndStyling(rareHolder, pull, context);
        }
    }

    private void ensureCommonShapes(@NonNull MaterialCardView cardView, @NonNull Context context) {
        if (shapeSingle != null) {
            return;
        }
        float radiusPx = 14f * context.getResources().getDisplayMetrics().density;
        ShapeAppearanceModel base = cardView.getShapeAppearanceModel();
        shapeSingle = base.toBuilder()
                .setTopLeftCornerSize(radiusPx)
                .setTopRightCornerSize(radiusPx)
                .setBottomLeftCornerSize(radiusPx)
                .setBottomRightCornerSize(radiusPx)
                .build();
        shapeTop = base.toBuilder()
                .setTopLeftCornerSize(radiusPx)
                .setTopRightCornerSize(radiusPx)
                .setBottomLeftCornerSize(0f)
                .setBottomRightCornerSize(0f)
                .build();
        shapeMiddle = base.toBuilder()
                .setTopLeftCornerSize(0f)
                .setTopRightCornerSize(0f)
                .setBottomLeftCornerSize(0f)
                .setBottomRightCornerSize(0f)
                .build();
        shapeBottom = base.toBuilder()
                .setTopLeftCornerSize(0f)
                .setTopRightCornerSize(0f)
                .setBottomLeftCornerSize(radiusPx)
                .setBottomRightCornerSize(radiusPx)
                .build();
    }

    @SuppressLint("ClickableViewAccessibility")
    private static void attachItemListeners(
            @NonNull RecyclerView.ViewHolder holder,
            @NonNull View clickTarget,
            @NonNull ImageView dragHandle,
            @Nullable PullsAdapter adapter
    ) {
        if (adapter == null) {
            return;
        }
        dragHandle.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN && adapter.dragListener != null) {
                adapter.dragListener.onStartDrag(holder);
            }
            return false;
        });

        clickTarget.setOnClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return;
            Pull currentPull = adapter.getItem(pos);
            if (currentPull == null) return;
            if (adapter.isSelectionMode) {
                adapter.toggleSelection(currentPull.getId());
            } else if (adapter.listener != null) {
                adapter.listener.onItemClick(currentPull);
            }
        });

        clickTarget.setOnLongClickListener(v -> {
            int pos = holder.getBindingAdapterPosition();
            if (pos == RecyclerView.NO_POSITION) return false;
            Pull currentPull = adapter.getItem(pos);
            if (currentPull == null) return false;
            if (!adapter.isSelectionMode && adapter.longClickListener != null) {
                adapter.longClickListener.onItemLongClick(currentPull);
                return true;
            } else if (adapter.isSelectionMode) {
                adapter.toggleSelection(currentPull.getId());
                return true;
            }
            return false;
        });
    }

    private void applyCommonSelectionAndStyling(@NonNull CommonPullViewHolder holder, Pull pull, Context context) {
        boolean isSelected = isSelectionMode && selectedPullIds.contains(pull.getId());
        holder.ivDragHandle.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);
        if (isSelected) {
            holder.cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_row_selected_bg));
        } else {
            holder.cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.card_bg));
        }
    }

    private void applyRareSelectionAndStyling(@NonNull RarePullViewHolder holder, Pull pull, Context context) {
        RareType rareType = RareType.from(pull.getDropRare(), currentGameType);
        boolean isSelected = isSelectionMode && selectedPullIds.contains(pull.getId());

        holder.ivDragHandle.setVisibility(isSelectionMode ? View.VISIBLE : View.GONE);

        if (isSelected) {
            holder.cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.pull_row_selected_bg));
            holder.cardView.setStrokeColor(ContextCompat.getColor(context, R.color.pull_row_selected_stroke));
            holder.cardView.setStrokeWidth((int) (2f * context.getResources().getDisplayMetrics().density));
        } else {
            holder.cardView.setStrokeWidth((int) (context.getResources().getDisplayMetrics().density));
        }

        if (rareType == RareType.LEGENDARY) {
            if (!isSelected) {
                holder.cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_gold_bg));
                holder.cardView.setStrokeColor(ContextCompat.getColor(context, R.color.rare_legendary));
            }
            holder.badgeCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.rare_legendary));
            holder.tvPityBadge.setTextColor(ContextCompat.getColor(context, R.color.white));
            holder.tvPityBadge.setText(String.format(context.getString(R.string.pity_pull_at), pull.getPityNumber()));

            holder.dropRare.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
            holder.dropType.setTextColor(ContextCompat.getColor(context, R.color.text));

            PityStatus pityStatus = pull.getPityStatus();
            if (pityStatus != null && pityStatus != PityStatus.NONE) {
                holder.tvOutcome.setVisibility(View.VISIBLE);
                holder.tvOutcome.setText(context.getString(pityStatus.getLabelResId()));
                if (pityStatus == PityStatus.LOSS_50_50) {
                    holder.tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.missed));
                } else if (pityStatus == PityStatus.WIN_50_50) {
                    holder.tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.checked));
                } else {
                    holder.tvOutcome.setTextColor(ContextCompat.getColor(context, R.color.rare_legendary));
                }
            } else {
                holder.tvOutcome.setVisibility(View.GONE);
            }
        } else {
            if (!isSelected) {
                holder.cardView.setCardBackgroundColor(ContextCompat.getColor(context, R.color.badge_purple_bg));
                holder.cardView.setStrokeColor(ContextCompat.getColor(context, R.color.rare_epic));
            }
            holder.badgeCard.setCardBackgroundColor(ContextCompat.getColor(context, R.color.rare_epic));
            holder.tvPityBadge.setTextColor(ContextCompat.getColor(context, R.color.white));
            holder.tvPityBadge.setText(String.format(context.getString(R.string.pity_pull_at), pull.getPity4StarNumber()));

            holder.dropRare.setTextColor(ContextCompat.getColor(context, R.color.rare_epic));
            holder.dropType.setTextColor(ContextCompat.getColor(context, R.color.text));
            holder.tvOutcome.setVisibility(View.GONE);
        }
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        final View rootView;
        final TextView tvHeader;

        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            rootView = itemView.findViewById(R.id.ll_pull_header_root);
            tvHeader = itemView.findViewById(R.id.tv_pull_group_header);
        }
    }

    public static class CommonPullViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardView;
        final TextView tvPityBadge;
        final TextView dropRare;
        final TextView dropType;
        final ImageView ivDragHandle;
        final View divider;

        public CommonPullViewHolder(@NonNull View itemView) {
            this(itemView, null);
        }

        CommonPullViewHolder(@NonNull View itemView, @Nullable PullsAdapter adapter) {
            super(itemView);
            cardView = itemView.findViewById(R.id.card_pull_common);
            tvPityBadge = itemView.findViewById(R.id.tv_pity_badge);
            dropRare = itemView.findViewById(R.id.dropRare);
            dropType = itemView.findViewById(R.id.dropType);
            ivDragHandle = itemView.findViewById(R.id.iv_drag_handle);
            divider = itemView.findViewById(R.id.view_common_divider);
            attachItemListeners(this, cardView, ivDragHandle, adapter);
        }
    }

    public static class RarePullViewHolder extends RecyclerView.ViewHolder {
        final MaterialCardView cardView;
        final MaterialCardView badgeCard;
        final TextView tvPityBadge;
        final MaterialCardView cardAvatar;
        final ImageView ivPullAvatar;
        final TextView tvAvatarLetter;
        final TextView dropRare;
        final TextView dropType;
        final TextView tvOutcome;
        final ImageView ivDragHandle;

        public RarePullViewHolder(@NonNull View itemView) {
            this(itemView, null);
        }

        RarePullViewHolder(@NonNull View itemView, @Nullable PullsAdapter adapter) {
            super(itemView);
            cardView = itemView.findViewById(R.id.card_pull);
            badgeCard = itemView.findViewById(R.id.badge_pity_count);
            tvPityBadge = itemView.findViewById(R.id.tv_pity_badge);
            cardAvatar = itemView.findViewById(R.id.card_avatar);
            ivPullAvatar = itemView.findViewById(R.id.iv_pull_avatar);
            tvAvatarLetter = itemView.findViewById(R.id.tv_avatar_letter);
            dropRare = itemView.findViewById(R.id.dropRare);
            dropType = itemView.findViewById(R.id.dropType);
            tvOutcome = itemView.findViewById(R.id.tv_pull_outcome);
            ivDragHandle = itemView.findViewById(R.id.iv_drag_handle);
            attachItemListeners(this, cardView, ivDragHandle, adapter);
        }
    }
}
