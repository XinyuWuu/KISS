package fr.neamar.kiss.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.Interpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.neamar.kiss.R;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * The search screen drawn over an embedding app's screen: the embedding app gives MainActivity a
 * translucent window whose background (the theme's) can fade. The search bar (and the views passed
 * as fixed) stay where they are; the background and the results fade in when search opens, follow a
 * back gesture and fade out when search is left.
 * Material's emphasized curves; instant when the system removes animations.
 */
public final class OverlaySurface {

    private static final Interpolator ENTER = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);
    private static final Interpolator EXIT = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    private static final long ENTER_MS = 250;
    private static final long EXIT_MS = 200;
    private static final long CANCEL_MS = 150;
    private static final float SHIFT_DP = 24;
    /** How far a back gesture fades the screen before it is committed. */
    private static final float BACK_PREVIEW = 0.6f;
    /** {@code adb shell setprop log.tag.KissOverlay DEBUG} logs the motion's steps. */
    private static final String TAG = "KissOverlay";

    private final Activity activity;
    private final ViewGroup root;
    private final Drawable background;
    private final Set<View> fixed;
    /** Fade without moving (the favourites, which lie on the embedding app's dock). */
    private final Set<View> inPlace = new HashSet<>();
    private final float shift;
    private float fraction = 1f;
    private boolean entering;
    private boolean leaving;
    @Nullable
    private ValueAnimator animator;

    public OverlaySurface(@NonNull Activity activity, @NonNull View... fixed) {
        this.activity = activity;
        ViewGroup content = activity.findViewById(android.R.id.content);
        root = (ViewGroup) content.getChildAt(0);
        TypedArray attrs = activity.getTheme().obtainStyledAttributes(
                new int[]{android.R.attr.windowBackground});
        Drawable drawable = attrs.getDrawable(0);
        attrs.recycle();
        background = drawable != null ? drawable.mutate() : new ColorDrawable(Color.TRANSPARENT);
        // The window keeps the background (behind the system bars too); only its alpha changes.
        // It does not show the wallpaper itself: the embedding app's screen below does.
        activity.getWindow().setBackgroundDrawable(background);
        activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        activity.getWindow().setFormat(PixelFormat.TRANSLUCENT);
        this.fixed = new HashSet<>(Arrays.asList(fixed));
        shift = SHIFT_DP * activity.getResources().getDisplayMetrics().density;
        applySystemBarsAppearance();
    }

    /** These views fade but do not move. */
    public void fadeInPlace(@NonNull View... views) {
        inPlace.addAll(Arrays.asList(views));
    }

    /** Before the first frame of an opening: the background and the results are not shown yet. */
    public void prepareEnter() {
        debug("prepareEnter");
        cancel();
        for (View view : fixed) {
            view.setAlpha(1f);
        }
        leaving = false;
        entering = ValueAnimator.areAnimatorsEnabled();
        set(entering ? 0f : 1f);
    }

    /** The screen is shown (onResume): the background and the results fade in. */
    public void playEnter() {
        if (!entering) {
            return;
        }
        entering = false;
        debug("playEnter");
        animateTo(1f, ENTER_MS, ENTER, null);
    }

    /**
     * Leaves search: the background and the results fade out over the embedding app's screen, then
     * the activity finishes without a window animation. {@code then} runs before finishing.
     */
    public void leave(@Nullable Runnable then) {
        debug("leave from " + fraction + (leaving ? " (already leaving)" : ""));
        if (leaving) {
            return;
        }
        leaving = true;
        entering = false;
        Runnable finish = () -> {
            // Nothing of search is left to see: the system animates a closing task (not only an
            // activity) with its own animation, which must have nothing to move. The embedding
            // app's bar is below the fixed views, at the same place.
            for (View view : fixed) {
                view.setAlpha(0f);
            }
            if (then != null) {
                then.run();
            }
            activity.finish();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE,
                        R.anim.kiss_none, R.anim.kiss_none);
            } else {
                activity.overridePendingTransition(R.anim.kiss_none, R.anim.kiss_none);
            }
        };
        if (!ValueAnimator.areAnimatorsEnabled()) {
            cancel();
            finish.run();
            return;
        }
        animateTo(0f, Math.max(1, (long) (EXIT_MS * fraction)), EXIT, finish);
    }

    /** A back gesture in progress (0 to 1): the screen starts to fade, the bar stays. */
    public void onBackProgressed(float progress) {
        if (leaving) {
            return;
        }
        cancel();
        set(1f - BACK_PREVIEW * progress);
    }

    public void onBackCancelled() {
        if (!leaving) {
            animateTo(1f, CANCEL_MS, ENTER, null);
        }
    }

    private void animateTo(float target, long duration, Interpolator interpolator,
                           @Nullable Runnable end) {
        cancel();
        ValueAnimator animation = ValueAnimator.ofFloat(fraction, target);
        animation.setDuration(duration);
        animation.setInterpolator(interpolator);
        animation.addUpdateListener(a -> set((float) a.getAnimatedValue()));
        animation.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator a) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator a) {
                if (animator == a) {
                    animator = null;
                }
                if (!cancelled && end != null) {
                    end.run();
                }
            }
        });
        animator = animation;
        animation.start();
    }

    private void cancel() {
        if (animator != null) {
            ValueAnimator running = animator;
            animator = null;
            running.cancel();
        }
    }

    private static void debug(String message) {
        if (Log.isLoggable(TAG, Log.DEBUG)) {
            Log.d(TAG, message);
        }
    }

    private void set(float value) {
        fraction = value;
        background.setAlpha(Math.round(255 * value));
        float offset = (1 - value) * shift;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (!fixed.contains(child)) {
                child.setAlpha(value);
                child.setTranslationY(inPlace.contains(child) ? 0f : offset);
            }
        }
    }

    /** Status and navigation bar icons that suit the background (dark icons on a light one). */
    private void applySystemBarsAppearance() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R
                || !(background instanceof ColorDrawable)) {
            return;
        }
        int color = ((ColorDrawable) background).getColor();
        WindowInsetsController controller = activity.getWindow().getInsetsController();
        if (Color.alpha(color) < 128 || controller == null) {
            return;
        }
        int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        controller.setSystemBarsAppearance(Color.luminance(color) > 0.5f ? mask : 0, mask);
    }
}
