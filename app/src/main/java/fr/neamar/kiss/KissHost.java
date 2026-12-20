package fr.neamar.kiss;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ShortcutInfo;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import fr.neamar.kiss.pojo.AppPojo;

/**
 * An app that embeds KISS as its search screen (see {@link KissApplication#setHost}).
 * <p>
 * Embedded, {@link MainActivity} is a search screen drawn over the host's own screen. The host
 * keeps what a launcher owns: its view of all apps, app icons and menus, home screen
 * gestures, widgets and settings. Every method except {@link #showAllApps} has a default that
 * keeps KISS's own behaviour.
 */
public interface KissHost {

    /** Live notification dots of the host, used instead of KISS's stored notification keys. */
    interface NotificationDots {
        boolean hasDot(@NonNull Context context, @NonNull String packageName,
                @NonNull UserHandle user);
    }

    // All apps

    /**
     * Shows the host's view of all apps (launcher button, "all apps" actions) instead of
     * KISS's list.
     *
     * @return true if the host shows them
     */
    boolean showAllApps(@NonNull Activity activity);

    /** The launcher button's icon for the host's view of all apps; null keeps KISS's icon. */
    @Nullable
    default Drawable allAppsIcon(@NonNull Context context) {
        return null;
    }

    // How apps look

    /**
     * The host's icon for an app, so that results look like the host's own icons (icon pack,
     * shape and theming as in its view of all apps).
     *
     * @return the icon, or null to let KISS draw it
     */
    @Nullable
    default Drawable appIcon(@NonNull Context context, @NonNull ComponentName component,
            @NonNull UserHandle user) {
        return null;
    }

    /**
     * The host's icon for an app shortcut result, so that shortcuts look like the host's app icons.
     * It replaces both the shortcut's own icon and KISS's app badge.
     *
     * @return the icon, or null to let KISS draw the shortcut's icon with its app badge
     */
    @Nullable
    default Drawable shortcutIcon(@NonNull Context context, @NonNull ShortcutInfo shortcut) {
        return null;
    }

    /** The host's live notification dots, or null to use KISS's notification listener. */
    @Nullable
    default NotificationDots notificationDots() {
        return null;
    }

    // Menus

    /**
     * Shows the host's own menu for an app (long press on a result or a favourite), so that an
     * app has one menu wherever it appears.
     *
     * @param removeFromHistory set when the row comes from the history
     * @return true if the host showed its menu; false shows KISS's menu
     */
    default boolean showAppMenu(@NonNull Activity activity, @NonNull AppPojo app,
            @NonNull View anchor, @Nullable Runnable removeFromHistory) {
        return false;
    }

    /**
     * Shows the host's own menu for the search bar's menu button, so that the button opens the
     * same menu as on the host's screens. It replaces all of KISS's menu, settings included.
     *
     * @return true if the host showed its menu; false shows KISS's menu
     */
    default boolean showMainMenu(@NonNull Activity activity, @NonNull View anchor) {
        return false;
    }

    // Permissions and favourites

    /** Whether the host asks for contact access itself (an explicit setting), not on entry. */
    default boolean managesContactPermission() {
        return false;
    }

    /** Whether the search screen shows KISS's favourites. */
    default boolean showsSearchFavorites() {
        return true;
    }
}
