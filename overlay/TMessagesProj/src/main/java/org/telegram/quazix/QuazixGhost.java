/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import android.content.Context;
import android.content.SharedPreferences;

import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.RequestDelegate;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_account;
import org.telegram.tgnet.tl.TL_stories;

/**
 * Full ghost mode: read chats without sending read receipts, stay offline on the
 * server, and keep receiving others' online / last-seen updates as usual.
 *
 * Server limits still apply: sending a message briefly marks you online; this
 * class pushes offline again right after.
 */
public class QuazixGhost {

    private static final String PREF_KEY = "quazix_ghost";
    private static final int OFFLINE_AFTER_MS = 800;

    public static boolean isEnabled() {
        try {
            return prefs().getBoolean(PREF_KEY, false);
        } catch (Throwable ignore) {
            return false;
        }
    }

    public static void setEnabled(boolean enabled) {
        prefs().edit().putBoolean(PREF_KEY, enabled).apply();
        if (enabled) {
            goOffline();
        }
    }

    /**
     * Called at the start of ConnectionsManager.sendRequestInternal.
     * @return true when the request must not leave the device
     */
    public static boolean onSend(TLObject object, RequestDelegate onComplete) {
        if (!isEnabled() || object == null) {
            return false;
        }

        if (object instanceof TL_account.updateStatus) {
            ((TL_account.updateStatus) object).offline = true;
            return false;
        }

        if (isTyping(object) || isRead(object) || isStoryRead(object)) {
            replyFake(object, onComplete);
            return true;
        }

        if (isOutgoingMessage(object)) {
            Utilities.globalQueue.postRunnable(QuazixGhost::goOffline, OFFLINE_AFTER_MS);
        }
        return false;
    }

    public static void goOffline() {
        try {
            TL_account.updateStatus req = new TL_account.updateStatus();
            req.offline = true;
            ConnectionsManager.getInstance(org.telegram.messenger.UserConfig.selectedAccount)
                    .sendRequest(req, (response, error) -> {
                    });
        } catch (Throwable e) {
            FileLog.e(e);
        }
    }

    private static SharedPreferences prefs() {
        return ApplicationLoader.applicationContext.getSharedPreferences("mainconfig", Context.MODE_PRIVATE);
    }

    private static boolean isTyping(TLObject object) {
        return object instanceof TLRPC.TL_messages_setTyping
                || object instanceof TLRPC.TL_messages_setEncryptedTyping;
    }

    private static boolean isRead(TLObject object) {
        return object instanceof TLRPC.TL_messages_readHistory
                || object instanceof TLRPC.TL_messages_readEncryptedHistory
                || object instanceof TLRPC.TL_messages_readDiscussion
                || object instanceof TLRPC.TL_messages_readMessageContents
                || object instanceof TLRPC.TL_channels_readHistory
                || object instanceof TLRPC.TL_channels_readMessageContents
                || (object instanceof TLRPC.TL_messages_getMessagesViews
                    && ((TLRPC.TL_messages_getMessagesViews) object).increment);
    }

    private static boolean isStoryRead(TLObject object) {
        return object instanceof TL_stories.TL_stories_readStories
                || object instanceof TL_stories.TL_stories_incrementStoryViews;
    }

    private static boolean isOutgoingMessage(TLObject object) {
        return object instanceof TLRPC.TL_messages_sendMessage
                || object instanceof TLRPC.TL_messages_sendMedia
                || object instanceof TLRPC.TL_messages_sendMultiMedia
                || object instanceof TLRPC.TL_messages_sendInlineBotResult
                || object instanceof TLRPC.TL_messages_forwardMessages;
    }

    private static void replyFake(TLObject object, RequestDelegate onComplete) {
        if (onComplete == null) {
            return;
        }
        Utilities.stageQueue.postRunnable(() -> {
            try {
                if (object instanceof TLRPC.TL_channels_readHistory
                        || object instanceof TLRPC.TL_messages_readEncryptedHistory
                        || object instanceof TL_stories.TL_stories_readStories
                        || object instanceof TL_stories.TL_stories_incrementStoryViews
                        || isTyping(object)) {
                    onComplete.run(new TLRPC.TL_boolTrue(), null);
                } else if (object instanceof TLRPC.TL_messages_getMessagesViews) {
                    onComplete.run(new TLRPC.TL_messages_messageViews(), null);
                } else {
                    TLRPC.TL_messages_affectedMessages res = new TLRPC.TL_messages_affectedMessages();
                    res.pts = -1;
                    res.pts_count = 0;
                    onComplete.run(res, null);
                }
            } catch (Throwable e) {
                FileLog.e(e);
            }
        });
    }
}
