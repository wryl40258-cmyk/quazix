/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

/**
 * Bypasses "restrict saving content" / noforwards on channels and groups.
 *
 * Server rejects TL_messages_forwardMessages with CHAT_FORWARDS_RESTRICTED.
 * We force a re-send path (processForwardFromMyName) that uploads/sends the
 * media as a new message from the user, using the existing file reference
 * when possible (no full re-download).
 *
 * Also clears the local noforwards flag so UI and other checks do not block.
 * Every decision and every failure is logged under the tag QUAZIX_FORWARD
 * so a single failed transfer produces a clear line in logcat.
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
                // Any channel / group / supergroup message: always re-send.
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
            // Clear local flag so remaining client checks do not block save/forward UI.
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

    /** Call when a send/forward fails so the exact server error is visible in logcat. */
    public static void logSendError(String where, String errorText, MessageObject msg) {
        StringBuilder sb = new StringBuilder();
        sb.append("QUAZIX_FORWARD_ERROR where=").append(where);
        sb.append(" error=").append(errorText != null ? errorText : "null");
        if (msg != null) {
            sb.append(" msgId=").append(msg.getId());
            sb.append(" dialog=").append(msg.getDialogId());
            if (msg.messageOwner != null && msg.messageOwner.media != null) {
                sb.append(" media=").append(msg.messageOwner.media.getClass().getSimpleName());
            }
        }
        FileLog.e(sb.toString());
    }
}
