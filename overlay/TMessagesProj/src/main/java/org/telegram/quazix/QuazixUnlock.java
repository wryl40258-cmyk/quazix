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
 */
public class QuazixUnlock {

    /** True when this message must be copied as a new message instead of forwarded. */
    public static boolean mustCopy(MessageObject msg) {
        if (msg == null || msg.messageOwner == null) {
            return false;
        }
        if (msg.messageOwner.noforwards) {
            return true;
        }
        try {
            long did = msg.getDialogId();
            if (did < 0) {
                TLRPC.Chat chat = org.telegram.messenger.MessagesController.getInstance(msg.currentAccount).getChat(-did);
                if (chat != null && chat.noforwards) {
                    return true;
                }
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
