package ru.menshovanton.gachapoint.ui.animation;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.OneShotPreDrawListener;

import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.text.NumberFormat;

import ru.menshovanton.gachapoint.R;

public final class NumberCountAnimator {

    private static final Interpolator INERTIA_INTERPOLATOR = new PathInterpolator(0.10f, 0.90f, 0.20f, 1.0f);
    private static final Interpolator PROGRESS_INTERPOLATOR = new PathInterpolator(0.4f, 0.0f, 0.2f, 1.0f);
    private static final int PROGRESS_PRECISION = 1000;

    private NumberCountAnimator() {}

    @FunctionalInterface
    public interface Formatter {
        String format(int value);
    }

    private static class PendingAnimation {
        int targetValue;
        Formatter formatter;
        OneShotPreDrawListener preDrawListener;

        PendingAnimation(int targetValue, Formatter formatter) {
            this.targetValue = targetValue;
            this.formatter = formatter;
        }
    }

    private static class AnimationState {
        ValueAnimator animator;
        Formatter formatter;
        int targetValue;
        int currentValue;

        AnimationState(int targetValue, Formatter formatter) {
            this.targetValue = targetValue;
            this.formatter = formatter;
            this.currentValue = targetValue;
        }
    }

    private static class PendingProgressAnimation {
        int targetProgress;
        int max;
        OneShotPreDrawListener preDrawListener;
        Runnable animationRunnable;

        PendingProgressAnimation(int targetProgress, int max) {
            this.targetProgress = targetProgress;
            this.max = max;
        }
    }

    private static class ProgressAnimationState {
        ValueAnimator animator;
        int targetProgress;
        int currentProgress;

        ProgressAnimationState(int currentProgress, int targetProgress) {
            this.currentProgress = currentProgress;
            this.targetProgress = targetProgress;
        }
    }

    public static void cancel(@Nullable View view) {
        if (view == null) return;

        Object pendingNumberObj = view.getTag(R.id.tag_number_animator_pending);
        if (pendingNumberObj instanceof PendingAnimation) {
            PendingAnimation pending = (PendingAnimation) pendingNumberObj;
            if (pending.preDrawListener != null) {
                pending.preDrawListener.removeListener();
            }
            view.setTag(R.id.tag_number_animator_pending, null);
        }

        Object numberStateObj = view.getTag(R.id.tag_number_animator);
        if (numberStateObj instanceof AnimationState) {
            AnimationState state = (AnimationState) numberStateObj;
            if (state.animator != null) {
                state.animator.cancel();
                state.animator = null;
            }
        }

        Object pendingProgressObj = view.getTag(R.id.tag_progress_animator_pending);
        if (pendingProgressObj instanceof PendingProgressAnimation) {
            PendingProgressAnimation pending = (PendingProgressAnimation) pendingProgressObj;
            if (pending.preDrawListener != null) {
                pending.preDrawListener.removeListener();
            }
            if (pending.animationRunnable != null) {
                view.removeCallbacks(pending.animationRunnable);
            }
            view.setTag(R.id.tag_progress_animator_pending, null);
        }

        Object progressStateObj = view.getTag(R.id.tag_progress_animator);
        if (progressStateObj instanceof ProgressAnimationState) {
            ProgressAnimationState state = (ProgressAnimationState) progressStateObj;
            if (state.animator != null) {
                state.animator.cancel();
                state.animator = null;
            }
        }
    }

    public static void cancelAll(@Nullable View... views) {
        if (views == null) return;
        for (View view : views) {
            cancel(view);
        }
    }

    public static void setImmediate(@Nullable TextView textView, int value, @NonNull Formatter formatter) {
        if (textView == null) return;
        cancel(textView);
        AnimationState state = (AnimationState) textView.getTag(R.id.tag_number_animator);
        if (state == null) {
            state = new AnimationState(value, formatter);
            textView.setTag(R.id.tag_number_animator, state);
        } else {
            state.targetValue = value;
            state.currentValue = value;
            state.formatter = formatter;
        }
        textView.setText(formatter.format(value));
    }

    public static void setImmediate(@Nullable TextView textView, int value) {
        setImmediate(textView, value, String::valueOf);
    }

    public static void setImmediateFraction(@Nullable TextView textView, int currentVal, int maxVal) {
        if (textView == null) return;
        setImmediate(textView, currentVal, val -> textView.getContext().getString(R.string.fraction_format, val, maxVal));
    }

    public static void setImmediatePercent(@Nullable TextView textView, int targetPercent) {
        if (textView == null) return;
        setImmediate(textView, targetPercent, val -> textView.getContext().getString(R.string.percent_format, val));
    }

    private static int scaleProgress(int targetProgress, int max) {
        float ratio = (max > 0) ? Math.max(0f, Math.min(1f, (float) targetProgress / max)) : 0f;
        return Math.round(ratio * PROGRESS_PRECISION);
    }

    private static void ensurePrecisionMax(@NonNull ProgressBar progressBar) {
        if (progressBar.getMax() != PROGRESS_PRECISION) {
            progressBar.setMax(PROGRESS_PRECISION);
            if (progressBar instanceof LinearProgressIndicator) {
                ((LinearProgressIndicator) progressBar).setProgressCompat(0, false);
            } else {
                progressBar.setProgress(0);
            }
        }
    }

    private static void ensureProgressDetachListener(@NonNull ProgressBar progressBar) {
        if (progressBar.getTag(R.id.tag_progress_animator_listener) == null) {
            View.OnAttachStateChangeListener listener = new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                    cancel(v);
                }
            };
            progressBar.addOnAttachStateChangeListener(listener);
            progressBar.setTag(R.id.tag_progress_animator_listener, listener);
        }
    }

    private static void ensureNumberDetachListener(@NonNull TextView textView) {
        if (textView.getTag(R.id.tag_number_animator_listener) == null) {
            View.OnAttachStateChangeListener listener = new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                    cancel(v);
                }
            };
            textView.addOnAttachStateChangeListener(listener);
            textView.setTag(R.id.tag_number_animator_listener, listener);
        }
    }

    public static void setProgressImmediate(@Nullable ProgressBar progressBar, int targetProgress, int max) {
        if (progressBar == null) return;
        cancel(progressBar);
        ensurePrecisionMax(progressBar);

        int scaled = scaleProgress(targetProgress, max);

        if (progressBar instanceof LinearProgressIndicator) {
            ((LinearProgressIndicator) progressBar).setProgressCompat(scaled, false);
        } else {
            progressBar.setProgress(scaled);
        }

        ProgressAnimationState state = (ProgressAnimationState) progressBar.getTag(R.id.tag_progress_animator);
        if (state == null) {
            state = new ProgressAnimationState(scaled, scaled);
            progressBar.setTag(R.id.tag_progress_animator, state);
        } else {
            state.currentProgress = scaled;
            state.targetProgress = scaled;
        }
    }

    public static void setProgressImmediate(@Nullable ProgressBar progressBar, int targetProgress) {
        if (progressBar == null) return;
        setProgressImmediate(progressBar, targetProgress, progressBar.getMax());
    }

    public static void animateProgress(@Nullable ProgressBar progressBar, int targetProgress, int max) {
        if (progressBar == null) return;
        ensureProgressDetachListener(progressBar);
        ensurePrecisionMax(progressBar);

        int scaledTarget = scaleProgress(targetProgress, max);
        ProgressAnimationState state = (ProgressAnimationState) progressBar.getTag(R.id.tag_progress_animator);

        Object pendingObj = progressBar.getTag(R.id.tag_progress_animator_pending);
        if (pendingObj instanceof PendingProgressAnimation) {
            PendingProgressAnimation existing = (PendingProgressAnimation) pendingObj;
            existing.targetProgress = targetProgress;
            existing.max = max;
            return;
        }

        if (!progressBar.isAttachedToWindow() || !progressBar.isLaidOut()) {
            if (state == null) {
                if (progressBar instanceof LinearProgressIndicator) {
                    ((LinearProgressIndicator) progressBar).setProgressCompat(0, false);
                } else {
                    progressBar.setProgress(0);
                }
            }
            PendingProgressAnimation pending = new PendingProgressAnimation(targetProgress, max);
            Runnable startAfterFrame = () -> {
                Object currentObj = progressBar.getTag(R.id.tag_progress_animator_pending);
                progressBar.setTag(R.id.tag_progress_animator_pending, null);
                if (currentObj instanceof PendingProgressAnimation) {
                    PendingProgressAnimation p = (PendingProgressAnimation) currentObj;
                    if (progressBar.isAttachedToWindow() && progressBar.isLaidOut()) {
                        animateProgress(progressBar, p.targetProgress, p.max);
                    } else {
                        setProgressImmediate(progressBar, p.targetProgress, p.max);
                    }
                }
            };
            pending.animationRunnable = startAfterFrame;
            pending.preDrawListener = OneShotPreDrawListener.add(progressBar, () -> {
                if (progressBar.isAttachedToWindow() && progressBar.isLaidOut()) {
                    if (progressBar instanceof LinearProgressIndicator) {
                        ((LinearProgressIndicator) progressBar).setProgressCompat(0, false);
                    } else {
                        progressBar.setProgress(0);
                    }
                    progressBar.postOnAnimation(startAfterFrame);
                } else {
                    startAfterFrame.run();
                }
            });
            progressBar.setTag(R.id.tag_progress_animator_pending, pending);
            return;
        }

        if (progressBar instanceof LinearProgressIndicator) {
            if (state != null && state.animator != null) {
                state.animator.cancel();
                state.animator = null;
            }
            if (state == null) {
                state = new ProgressAnimationState(scaledTarget, scaledTarget);
                progressBar.setTag(R.id.tag_progress_animator, state);
            } else if (state.targetProgress == scaledTarget) {
                return;
            } else {
                state.currentProgress = scaledTarget;
                state.targetProgress = scaledTarget;
            }
            ((LinearProgressIndicator) progressBar).setProgressCompat(scaledTarget, true);
            return;
        }

        int startProgress;
        if (state != null && state.animator != null && state.animator.isRunning()) {
            if (state.targetProgress == scaledTarget) {
                return;
            }
            startProgress = (int) state.animator.getAnimatedValue();
            state.animator.cancel();
            state.animator = null;
            state.currentProgress = startProgress;
            state.targetProgress = scaledTarget;
        } else if (state != null) {
            if (state.targetProgress == scaledTarget && state.currentProgress == scaledTarget) {
                return;
            }
            startProgress = state.currentProgress;
            state.targetProgress = scaledTarget;
        } else {
            startProgress = progressBar.getProgress();
            state = new ProgressAnimationState(startProgress, scaledTarget);
            progressBar.setTag(R.id.tag_progress_animator, state);
        }

        if (startProgress == scaledTarget) {
            return;
        }

        startFallbackProgressAnimation(progressBar, state, startProgress, scaledTarget);
    }

    private static void startFallbackProgressAnimation(@NonNull ProgressBar progressBar,
                                                       @NonNull ProgressAnimationState state,
                                                       int startProgress,
                                                       int scaledTarget) {
        long duration = calculateProgressDuration(startProgress, scaledTarget);
        ValueAnimator animator = ValueAnimator.ofInt(startProgress, scaledTarget);
        animator.setDuration(duration);
        animator.setInterpolator(PROGRESS_INTERPOLATOR);
        animator.addUpdateListener(anim -> {
            if (!progressBar.isAttachedToWindow()) {
                anim.cancel();
                return;
            }
            int val = (int) anim.getAnimatedValue();
            state.currentProgress = val;
            progressBar.setProgress(val);
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
                state.animator = null;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                state.animator = null;
                if (!cancelled && progressBar.isAttachedToWindow()) {
                    state.currentProgress = scaledTarget;
                    progressBar.setProgress(scaledTarget);
                }
            }
        });
        state.animator = animator;
        animator.start();
    }

    public static void animateProgress(@Nullable ProgressBar progressBar, int targetProgress) {
        if (progressBar == null) return;
        animateProgress(progressBar, targetProgress, progressBar.getMax());
    }

    public static void animate(@Nullable TextView textView, int targetValue) {
        animate(textView, targetValue, String::valueOf);
    }

    public static void animateFormatted(@Nullable TextView textView, long targetValue) {
        if (textView == null) return;
        NumberFormat nf = NumberFormat.getIntegerInstance();
        animate(textView, (int) targetValue, nf::format);
    }

    public static void animateFraction(@Nullable TextView textView, int currentVal, int maxVal) {
        if (textView == null) return;
        animate(textView, currentVal, val -> textView.getContext().getString(R.string.fraction_format, val, maxVal));
    }

    public static void animatePercent(@Nullable TextView textView, int targetPercent) {
        if (textView == null) return;
        animate(textView, targetPercent, val -> textView.getContext().getString(R.string.percent_format, val));
    }

    private static long calculateProgressDuration(int start, int target) {
        int delta = Math.abs(target - start);
        if (delta <= 10) {
            return 220L;
        } else if (delta <= 100) {
            return 300L;
        } else {
            return 380L;
        }
    }

    private static long calculateNumberDuration(int start, int target) {
        int delta = Math.abs(target - start);
        if (delta <= 1) {
            return 240L;
        }
        double logScaled = Math.log10(delta + 1.0);
        return Math.min(780L, Math.max(260L, Math.round(240.0 + logScaled * 180.0)));
    }

    public static void animate(@Nullable TextView textView, int targetValue, @NonNull Formatter formatter) {
        if (textView == null) return;
        ensureNumberDetachListener(textView);

        AnimationState state = (AnimationState) textView.getTag(R.id.tag_number_animator);

        if (!textView.isAttachedToWindow() || !textView.isLaidOut()) {
            if (state != null && state.targetValue == targetValue && state.currentValue == targetValue) {
                state.formatter = formatter;
                textView.setText(formatter.format(targetValue));
                return;
            }
            if (state == null) {
                textView.setText(formatter.format(0));
            }
            Object existingObj = textView.getTag(R.id.tag_number_animator_pending);
            if (existingObj instanceof PendingAnimation) {
                PendingAnimation existing = (PendingAnimation) existingObj;
                existing.targetValue = targetValue;
                existing.formatter = formatter;
                return;
            }
            PendingAnimation pending = new PendingAnimation(targetValue, formatter);
            pending.preDrawListener = OneShotPreDrawListener.add(textView, () -> {
                Object currentObj = textView.getTag(R.id.tag_number_animator_pending);
                textView.setTag(R.id.tag_number_animator_pending, null);
                if (currentObj instanceof PendingAnimation) {
                    PendingAnimation p = (PendingAnimation) currentObj;
                    if (textView.isAttachedToWindow() && textView.isLaidOut()) {
                        animate(textView, p.targetValue, p.formatter);
                    } else {
                        setImmediate(textView, p.targetValue, p.formatter);
                    }
                }
            });
            textView.setTag(R.id.tag_number_animator_pending, pending);
            return;
        }

        Object pendingObj = textView.getTag(R.id.tag_number_animator_pending);
        if (pendingObj instanceof PendingAnimation) {
            PendingAnimation pending = (PendingAnimation) pendingObj;
            if (pending.preDrawListener != null) {
                pending.preDrawListener.removeListener();
            }
            textView.setTag(R.id.tag_number_animator_pending, null);
        }

        if (state != null && state.animator != null && state.animator.isRunning()) {
            if (state.targetValue == targetValue) {
                state.formatter = formatter;
                return;
            }

            int currentVal = (int) state.animator.getAnimatedValue();
            state.animator.cancel();
            state.animator = null;
            state.currentValue = currentVal;
            state.targetValue = targetValue;
            state.formatter = formatter;
            startAnimator(textView, state, currentVal, targetValue);
            return;
        }

        if (state == null) {
            state = new AnimationState(targetValue, formatter);
            state.currentValue = 0;
            textView.setTag(R.id.tag_number_animator, state);
            if (targetValue == 0) {
                textView.setText(formatter.format(0));
                return;
            }
            startAnimator(textView, state, 0, targetValue);
        } else {
            if (state.targetValue == targetValue && state.currentValue == targetValue) {
                state.formatter = formatter;
                textView.setText(formatter.format(targetValue));
                return;
            }
            int startVal = state.currentValue;
            state.targetValue = targetValue;
            state.formatter = formatter;
            startAnimator(textView, state, startVal, targetValue);
        }
    }

    private static void startAnimator(@NonNull TextView textView, @NonNull AnimationState state, int startValue, int targetValue) {
        if (startValue == targetValue) {
            state.currentValue = targetValue;
            textView.setText(state.formatter.format(targetValue));
            return;
        }

        long duration = calculateNumberDuration(startValue, targetValue);
        textView.setText(state.formatter.format(startValue));

        ValueAnimator animator = ValueAnimator.ofInt(startValue, targetValue);
        animator.setDuration(duration);
        animator.setInterpolator(INERTIA_INTERPOLATOR);

        animator.addUpdateListener(animation -> {
            if (!textView.isAttachedToWindow()) {
                animation.cancel();
                return;
            }
            int current = (int) animation.getAnimatedValue();
            if (current != state.currentValue) {
                state.currentValue = current;
                textView.setText(state.formatter.format(current));
            }
        });

        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                cancelled = true;
                state.animator = null;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                state.animator = null;
                if (!cancelled && textView.isAttachedToWindow()) {
                    state.currentValue = targetValue;
                    textView.setText(state.formatter.format(targetValue));
                }
            }
        });

        state.animator = animator;
        animator.start();
    }
}
