/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

/**
 * Lets the user forward / save content from chats that set "restrict saving content".
 * Server-side forward is blocked there, so the client re-sends the same media by
 * file reference (no full re-download) via processForwardFromMyName.
 *
 * Always prefers the copy path for any channel or group message. That avoids the
 * CHAT_FORWARDS_RESTRICTED error (failed message with "!") even when the local
 * chat object is stale or missing the noforwards flag. For unrestricted chats
 * this only drops attribution, which is intentional and safe.
 */
public class QuazixUnlock {

    /** True when this message must be copied as a new message instead of forwarded. */
    public static boolean mustCopy(MessageObject msg) {
        if (msg == null || msg.messageOwner == null) {
            return false;
        }
        // Explicit flag on the message itself.
        if (msg.messageOwner.noforwards) {
            return true;
        }
        try {
            long did = msg.getDialogId();
            // Any channel or group (supergroup / basic group): always re-send.
            // Covers protected content even when chat.noforwards is not (yet) set
            // in the local cache, and prevents the failed "!" bubble.
            if (did < 0) {
                return true;
            }
            // Message that originated from a channel/group peer (e.g. saved or forwarded).
            if (msg.messageOwner.peer_id != null &&
                    (msg.messageOwner.peer_id.channel_id != 0 || msg.messageOwner.peer_id.chat_id != 0)) {
                return true;
            }
        } catch (Throwable ignore) {
        }
        return false;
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
}
