/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import android.util.SparseArray;

import org.telegram.messenger.R;

/**
 * Texts in which the app speaks about itself. They win over the language packs that Telegram's
 * servers send, because those call every client "Telegram".
 */
public class QuazixStrings {

    private static final SparseArray<String[]> TEXTS = new SparseArray<>();

    private static void put(int id, String he, String en) {
        TEXTS.put(id, new String[]{he, en});
    }

    static {
        put(R.string.AppName, "QUAZIX", "QUAZIX");
        put(R.string.AppNameBeta, "QUAZIX", "QUAZIX");
        put(R.string.Page1Title, "QUAZIX", "QUAZIX");
        put(R.string.Page1Message,
                "צ'אט **לא מהעולם הזה**.\nלקוח עצמאי ולא רשמי, שעובד עם חשבון הטלגרם שלך.",
                "Chat that is **out of this world**.\nAn independent, unofficial client for your Telegram account.");
        put(R.string.Page2Message,
                "**QUAZIX** מתחברת ישר לשרתים של טלגרם,\nבלי תחנה באמצע.",
                "**QUAZIX** connects straight to Telegram's servers,\nwith nothing in between.");
        put(R.string.Page3Message,
                "**QUAZIX** חינמית, והקוד שלה פתוח לכולם.",
                "**QUAZIX** is free, and its code is open to everyone.");
        put(R.string.Page4Message,
                "**QUAZIX** שומרת על ההצפנה של טלגרם\nבדיוק כמו באפליקציה הרשמית.",
                "**QUAZIX** keeps Telegram's encryption\nexactly as in the official app.");
        put(R.string.Page5Message,
                "**QUAZIX** פותחת את כל הצ'אטים, הערוצים\nוהקבצים שכבר יש לך.",
                "**QUAZIX** opens all the chats, channels\nand files you already have.");
        put(R.string.Page6Message,
                "**QUAZIX** מסונכרנת עם הטלגרם שלך\nבכל מכשיר.",
                "**QUAZIX** stays in sync with your Telegram\non every device.");
        put(R.string.TelegramVersion,
                "QUAZIX %1$s\nלקוח לא רשמי, מבוסס Telegram " + Quazix.BASE_VERSION,
                "QUAZIX %1$s\nUnofficial client based on Telegram " + Quazix.BASE_VERSION);
        put(R.string.AppUpdate, "עדכון QUAZIX", "Update QUAZIX");
        put(R.string.AppUpdateBeta, "עדכון QUAZIX", "Update QUAZIX");
        put(R.string.UpdateTelegram, "עדכון QUAZIX", "Update QUAZIX");
        put(R.string.AppIconDefault, "אש", "Fire");
        put(R.string.AppIconVintage, "זהב", "Gold");
        put(R.string.AppIconAqua, "קרח", "Ice");
        put(R.string.AppIconPremium, "ורוד", "Pink");
        put(R.string.AppIconTurbo, "רעל", "Acid");
        put(R.string.AppIconNox, "ליקוי", "Eclipse");
    }

    /** The app's own text for this resource, or null when the usual lookup should go on. */
    public static String get(String key, int res) {
        String[] pair = null;
        if (res != 0) {
            pair = TEXTS.get(res);
        } else if ("AppName".equals(key)) {
            return Quazix.NAME;
        }
        return pair == null ? null : pair[Quazix.isHebrew() ? 0 : 1];
    }
}
