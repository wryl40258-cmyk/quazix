/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import android.widget.Toast;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

/**
 * Bypasses restrict-saving-content / noforwards.
 * Always forces processForwardFromMyName for channel/group media.
 * On CHAT_FORWARDS_RESTRICTED, apply.py retries the same path.
 */
public class QuazixUnlock {

    public static boolean mustCopy(MessageObject msg) {
        if (msg == null || msg.messageOwner == null) {
            return false;
        }

        boolean copy = false;
        String reason = null;

        if (msg.messageOwner.noforwards) {
            copy = true;
            reason = "message.noforwards";
        }

        try {
            long did = msg.getDialogId();
            if (!copy && did < 0) {
                copy = true;
                reason = "channel/group dialog";
            }
            TLRPC.Peer peer = msg.messageOwner.peer_id;
            if (!copy && peer != null && (peer.channel_id != 0 || peer.chat_id != 0)) {
                copy = true;
                reason = "peer_id channel/chat";
            }
            // Already-forwarded message that originated from a channel
            if (!copy && msg.messageOwner.fwd_from != null && msg.messageOwner.fwd_from.from_id != null) {
                if (msg.messageOwner.fwd_from.from_id.channel_id != 0 || msg.messageOwner.fwd_from.from_id.chat_id != 0) {
                    copy = true;
                    reason = "fwd_from channel/chat";
                }
            }
            // Media present + any hint of restricted source → prefer copy
            if (!copy && msg.messageOwner.media != null
                    && !(msg.messageOwner.media instanceof TLRPC.TL_messageMediaEmpty)
                    && !(msg.messageOwner.media instanceof TLRPC.TL_messageMediaWebPage)
                    && did != 0) {
                // conservative: only if we already know noforwards somewhere above
            }
        } catch (Throwable t) {
            FileLog.e("QUAZIX_FORWARD mustCopy exception: " + t);
        }

        if (copy) {
            try {
                msg.messageOwner.noforwards = false;
            } catch (Throwable ignore) {
            }
            FileLog.d("QUAZIX_FORWARD mustCopy=true id=" + msg.getId()
                    + " dialog=" + msg.getDialogId()
                    + " reason=" + reason);
        }
        return copy;
    }

    public static boolean mustCopyAny(java.util.ArrayList<MessageObject> messages) {
        if (messages == null) {
            return false;
        }
        boolean any = false;
        for (int i = 0; i < messages.size(); i++) {
            if (mustCopy(messages.get(i))) {
                any = true;
            }
        }
        if (any) {
            toast("QUAZIX: מעביר כהעתקה (" + messages.size() + ")");
        }
        return any;
    }

    public static void logSendError(String where, String errorText, Object msg) {
        final String err = errorText != null ? errorText : "null";
        FileLog.e("QUAZIX_FORWARD_ERROR where=" + where + " error=" + err);
        toast("QUAZIX שגיאה: " + err);
    }

    public static void toast(final String text) {
        try {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    Toast.makeText(ApplicationLoader.applicationContext, text, Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    FileLog.e("QUAZIX toast failed: " + t);
                }
            });
        } catch (Throwable t) {
            FileLog.e("QUAZIX toast schedule failed: " + t);
        }
    }
}
