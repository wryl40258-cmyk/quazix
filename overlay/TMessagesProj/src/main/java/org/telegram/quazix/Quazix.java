/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import org.telegram.messenger.LocaleController;

import java.util.Locale;

/** Build constants (the values between @ signs are filled in by tools/apply.py) and small helpers. */
public class Quazix {

    public static final String NAME = "QUAZIX";
    public static final String BASE_VERSION = "@BASE_VERSION@";
    public static final String SOURCE_URL = "@SOURCE_URL@";
    public static final String UPDATE_URL = "@UPDATE_URL@";
    public static final String DOWNLOAD_URL = "@DOWNLOAD_URL@";

    /** False when the build has no Firebase project of its own: Google push cannot work then. */
    public static final boolean HAS_PUSH = "@HAS_PUSH@".equals("yes");

    /** Accent id of the QUAZIX colors inside the "Night" theme. */
    public static final int ACCENT_ID = 14;

    /** Size in bytes of the APK offered by the last update check, 0 when unknown. */
    public static volatile long updateSize;

    public static boolean isHebrew() {
        String lang = null;
        try {
            LocaleController.LocaleInfo info = LocaleController.getInstance().getCurrentLocaleInfo();
            if (info != null && !"en".equals(info.shortName)) {
                lang = info.shortName;
            }
        } catch (Throwable ignore) {
        }
        if (lang == null) {
            lang = Locale.getDefault().getLanguage();
        }
        return lang.startsWith("he") || lang.startsWith("iw");
    }

    /** Picks the Hebrew or the English text by the language of the app. */
    public static String text(String he, String en) {
        return isHebrew() ? he : en;
    }
}
