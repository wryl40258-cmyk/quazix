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
 * Bypasses "restrict saving content" / noforwards on channels and groups.
 * Forces re-send via processForwardFromMyName instead of server forward.
 * On failure: logs QUAZIX_FORWARD_ERROR and shows a Toast with the exact server error.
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
                reason = "dialogId<0 (channel/group)";
            }
            if (!copy && msg.messageOwner.peer_id != null) {
                if (msg.messageOwner.peer_id.channel_id != 0 || msg.messageOwner.peer_id.chat_id != 0) {
                    copy = true;
                    reason = "peer_id channel/chat";
                }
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
                    + " reason=" + reason
                    + " media=" + (msg.messageOwner.media != null ? msg.messageOwner.media.getClass().getSimpleName() : "null"));
        }
        return copy;
    }

    public static boolean mustCopyAny(java.util.ArrayList<MessageObject> messages) {
        if (messages == null) {
            return false;
        }
        for (int i = 0; i < messages.size(); i++) {
            if (mustCopy(messages.get(i))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Log a failed send/forward and show the exact error on screen (Toast),
     * so it can be photographed without adb.
     */
    public static void logSendError(String where, String errorText, Object msg) {
        final String err = errorText != null ? errorText : "null";
        StringBuilder sb = new StringBuilder();
        sb.append("QUAZIX_FORWARD_ERROR where=").append(where);
        sb.append(" error=").append(err);
        try {
            if (msg instanceof MessageObject) {
                MessageObject mo = (MessageObject) msg;
                sb.append(" msgId=").append(mo.getId());
                sb.append(" dialog=").append(mo.getDialogId());
            } else if (msg instanceof TLRPC.Message) {
                TLRPC.Message m = (TLRPC.Message) msg;
                sb.append(" msgId=").append(m.id);
                if (m.peer_id != null) {
                    sb.append(" peer_channel=").append(m.peer_id.channel_id);
                }
            }
        } catch (Throwable ignore) {
        }
        FileLog.e(sb.toString());

        final String toastText = "QUAZIX: " + err;
        try {
            AndroidUtilities.runOnUIThread(() -> {
                try {
                    Toast.makeText(ApplicationLoader.applicationContext, toastText, Toast.LENGTH_LONG).show();
                } catch (Throwable t) {
                    FileLog.e("QUAZIX_FORWARD toast failed: " + t);
                }
            });
        } catch (Throwable t) {
            FileLog.e("QUAZIX_FORWARD toast schedule failed: " + t);
        }
    }
}
