package fr.neamar.kiss;

import android.app.Application;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.Nullable;

import fr.neamar.kiss.db.DBHelper;
import fr.neamar.kiss.forwarder.InterfaceTweaks;
import fr.neamar.kiss.utils.IconPackCache;

public class KissApplication extends Application {

    /**
     * Number of ms to wait, after a click occurred, to record a launch
     * Setting this value to 0 removes all animations
     */
    public static final int TOUCH_DELAY = 120;
    private volatile DataHandler dataHandler;
    private volatile RootHandler rootHandler;
    private volatile IconsHandler iconsPackHandler;
    private final IconPackCache mIconPackCache = new IconPackCache();
    private final MimeTypeCache mimeTypeCache = new MimeTypeCache();

    private static KissApplication sEmbedded;
    @Nullable
    private static KissHost sHost;

    /** Embeds KISS in another app (call from that app's Application#onCreate()). */
    public static void setHost(@Nullable KissHost host) {
        sHost = host;
    }

    @Nullable
    public static KissHost getHost() {
        return sHost;
    }

    /** Whether KISS runs embedded in another app (see {@link KissHost}). */
    public static boolean isEmbedded() {
        return sHost != null;
    }

    @Nullable
    public static KissHost.NotificationDots getHostNotificationDots() {
        return sHost == null ? null : sHost.notificationDots();
    }

    public static boolean showsSearchFavorites() {
        return sHost == null || sHost.showsSearchFavorites();
    }

    public static KissApplication getApplication(Context context) {
        if (context instanceof KissApplication) {
            return (KissApplication) context;
        }
        Context app = context.getApplicationContext();
        if (app instanceof KissApplication) {
            return (KissApplication) app;
        }
        // Embedded in another app (the host owns the Application class):
        // KISS keeps its own state in a companion object bound to the host.
        synchronized (KissApplication.class) {
            if (sEmbedded == null) {
                KissApplication embedded = new KissApplication();
                embedded.attachBaseContext(app);
                app.registerComponentCallbacks(embedded);
                embedded.onCreate();
                sEmbedded = embedded;
            }
            return sEmbedded;
        }
    }

    /**
     * False when the process runs in restricted mode (backup/restore) with a
     * plain Application, true in KISS or in an app that embeds KISS.
     */
    public static boolean isUsable(Application app) {
        return app instanceof KissApplication || app.getClass() != Application.class;
    }

    public static IconPackCache iconPackCache(Context ctx) {
        return getApplication(ctx).mIconPackCache;
    }

    public DataHandler getDataHandler() {
        if (dataHandler == null) {
            synchronized (this) {
                if (dataHandler == null) {
                    dataHandler = new DataHandler(this);
                }
            }
        }
        return dataHandler;
    }

    public RootHandler getRootHandler() {
        if (rootHandler == null) {
            synchronized (this) {
                if (rootHandler == null) {
                    rootHandler = new RootHandler(this);
                }
            }
        }
        return rootHandler;
    }

    public void resetRootHandler(Context ctx) {
        rootHandler.resetRootHandler(ctx);
    }

    public IconsHandler getIconsHandler() {
        if (iconsPackHandler == null) {
            synchronized (this) {
                if (iconsPackHandler == null) {
                    iconsPackHandler = new IconsHandler(this);
                }
            }
        }

        return iconsPackHandler;
    }

    public void resetIconsHandler() {
        iconsPackHandler = new IconsHandler(this);
    }

    public static MimeTypeCache getMimeTypeCache(Context ctx) {
        return getApplication(ctx).mimeTypeCache;
    }

    /**
     * Release memory when the UI becomes hidden or when system resources become low.
     *
     * @param level the memory-related event that was raised.
     */
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);

        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            // this is called every time the screen is off
            SQLiteDatabase.releaseMemory();
            mIconPackCache.clearCache(this);
            mimeTypeCache.clearCache();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        DBHelper.initDatabase(this);
        InterfaceTweaks.setDefaultNightMode(this);
    }
}
