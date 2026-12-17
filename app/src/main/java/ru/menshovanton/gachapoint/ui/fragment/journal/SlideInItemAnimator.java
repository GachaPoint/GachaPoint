package ru.menshovanton.gachapoint.ui.fragment.journal;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SlideInItemAnimator extends DefaultItemAnimator {

    private static final long INITIAL_ADD_DURATION_MS = 170L;
    private static final long STAGGER_STEP_MS = 14L;
    private static final int MAX_STAGGER_ITEMS = 8;
    private static final float TRANSLATION_Y_DP = 8f;

    private final DecelerateInterpolator interpolator = new DecelerateInterpolator(1.5f);
    private final List<RecyclerView.ViewHolder> pendingSlideAdds = new ArrayList<>();
    private final List<RecyclerView.ViewHolder> runningSlideAdds = new ArrayList<>();
    private boolean initialRevealEnabled = true;
    private boolean suppressAddAnimations = false;

    public SlideInItemAnimator() {
        setAddDuration(INITIAL_ADD_DURATION_MS);
        setMoveDuration(180);
        setRemoveDuration(140);
        setChangeDuration(160);
        setSupportsChangeAnimations(false);
    }

    public void setInitialRevealEnabled(boolean enabled) {
        this.initialRevealEnabled = enabled;
    }

    public void setSuppressAddAnimations(boolean suppress) {
        this.suppressAddAnimations = suppress;
    }

    @Override
    public boolean animateAdd(@NonNull RecyclerView.ViewHolder holder) {
        if (suppressAddAnimations) {
            endAnimation(holder);
            dispatchAddFinished(holder);
            return false;
        }
        if (!initialRevealEnabled) {
            return super.animateAdd(holder);
        }
        endAnimation(holder);
        View view = holder.itemView;
        view.setAlpha(0f);
        view.setTranslationY(view.getContext().getResources().getDisplayMetrics().density * TRANSLATION_Y_DP);
        pendingSlideAdds.add(holder);
        return true;
    }

    @Override
    public void runPendingAnimations() {
        super.runPendingAnimations();
        if (pendingSlideAdds.isEmpty()) {
            return;
        }
        initialRevealEnabled = false;
        List<RecyclerView.ViewHolder> adds = new ArrayList<>(pendingSlideAdds);
        pendingSlideAdds.clear();
        adds.sort(Comparator.comparingInt(RecyclerView.ViewHolder::getBindingAdapterPosition));

        for (int i = 0; i < adds.size(); i++) {
            RecyclerView.ViewHolder holder = adds.get(i);
            View view = holder.itemView;
            long delay = Math.min(i, MAX_STAGGER_ITEMS) * STAGGER_STEP_MS;
            runningSlideAdds.add(holder);
            dispatchAddStarting(holder);
            view.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(delay)
                    .setDuration(INITIAL_ADD_DURATION_MS)
                    .setInterpolator(interpolator)
                    .setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationCancel(Animator animation) {
                            view.setAlpha(1f);
                            view.setTranslationY(0f);
                        }

                        @Override
                        public void onAnimationEnd(Animator animation) {
                            view.animate().setListener(null);
                            view.setAlpha(1f);
                            view.setTranslationY(0f);
                            if (runningSlideAdds.remove(holder)) {
                                dispatchAddFinished(holder);
                            }
                            if (!isRunning()) {
                                dispatchAnimationsFinished();
                            }
                        }
                    })
                    .start();
        }
    }

    @Override
    public void endAnimation(@NonNull RecyclerView.ViewHolder item) {
        boolean cancelledSlide = false;
        if (pendingSlideAdds.remove(item)) {
            cancelledSlide = true;
            dispatchAddFinished(item);
        }
        if (runningSlideAdds.remove(item)) {
            cancelledSlide = true;
            item.itemView.animate().setListener(null);
            item.itemView.animate().cancel();
            dispatchAddFinished(item);
        }
        super.endAnimation(item);
        if (cancelledSlide || !isRunning()) {
            resetViewState(item.itemView);
        }
        if (!isRunning()) {
            dispatchAnimationsFinished();
        }
    }

    @Override
    public void endAnimations() {
        for (int i = pendingSlideAdds.size() - 1; i >= 0; i--) {
            RecyclerView.ViewHolder holder = pendingSlideAdds.get(i);
            resetViewState(holder.itemView);
            dispatchAddFinished(holder);
        }
        pendingSlideAdds.clear();

        List<RecyclerView.ViewHolder> runningCopy = new ArrayList<>(runningSlideAdds);
        runningSlideAdds.clear();
        for (RecyclerView.ViewHolder holder : runningCopy) {
            holder.itemView.animate().setListener(null);
            holder.itemView.animate().cancel();
            resetViewState(holder.itemView);
            dispatchAddFinished(holder);
        }
        super.endAnimations();
    }

    private void resetViewState(@NonNull View view) {
        view.setAlpha(1f);
        view.setTranslationX(0f);
        view.setTranslationY(0f);
        view.setScaleX(1f);
        view.setScaleY(1f);
    }

    @Override
    public boolean isRunning() {
        return super.isRunning() || !pendingSlideAdds.isEmpty() || !runningSlideAdds.isEmpty();
    }
}
