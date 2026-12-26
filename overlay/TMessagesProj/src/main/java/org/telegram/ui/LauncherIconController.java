package org.telegram.ui;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.R;

public class LauncherIconController {
    public static void tryFixLauncherIconIfNeeded() {
        for (LauncherIcon icon : LauncherIcon.values()) {
            if (isEnabled(icon)) {
                return;
            }
        }

        setIcon(LauncherIcon.DEFAULT);
    }

    public static boolean isEnabled(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        int i = ctx.getPackageManager().getComponentEnabledSetting(icon.getComponentName(ctx));
        return i == PackageManager.COMPONENT_ENABLED_STATE_ENABLED || i == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && icon == LauncherIcon.DEFAULT;
    }

    public static void setIcon(LauncherIcon icon) {
        Context ctx = ApplicationLoader.applicationContext;
        PackageManager pm = ctx.getPackageManager();
        for (LauncherIcon i : LauncherIcon.values()) {
            pm.setComponentEnabledSetting(i.getComponentName(ctx), i == icon ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED :
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        }
    }

    // QUAZIX: the app's own six icons, none of them locked
    public enum LauncherIcon {
        DEFAULT("DefaultIcon", R.mipmap.quazix_fg_fire, R.string.AppIconDefault),
        VINTAGE("VintageIcon", R.mipmap.quazix_fg_gold, R.string.AppIconVintage),
        AQUA("AquaIcon", R.mipmap.quazix_fg_ice, R.string.AppIconAqua),
        PREMIUM("PremiumIcon", R.mipmap.quazix_fg_pink, R.string.AppIconPremium),
        TURBO("TurboIcon", R.mipmap.quazix_fg_acid, R.string.AppIconTurbo),
        NOX("NoxIcon", R.mipmap.quazix_fg_eclipse, R.string.AppIconNox);

        public final String key;
        public final int background;
        public final int foreground;
        public final int title;
        public final boolean premium;

        private ComponentName componentName;

        public ComponentName getComponentName(Context ctx) {
            if (componentName == null) {
                componentName = new ComponentName(ctx.getPackageName(), "org.telegram.messenger." + key);
            }
            return componentName;
        }

        LauncherIcon(String key, int foreground, int title) {
            this.key = key;
            this.background = R.drawable.quazix_icon_bg;
            this.foreground = foreground;
            this.title = title;
            this.premium = false;
        }
    }
}
