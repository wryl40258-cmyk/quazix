/*
 * QUAZIX - an independent, unofficial client built on Telegram for Android.
 * Licensed under GNU GPL v. 2 or later, like the project it is based on (see LICENSE).
 */
package org.telegram.quazix;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BetaUpdate;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.browser.Browser;
import org.telegram.ui.ActionBar.BottomSheet;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Stories.recorder.ButtonWithCounterView;

import java.io.File;
import java.util.Locale;

/** The "new version" screen: what is new, the download with its progress, and the install step. */
public class QuazixUpdateSheet extends BottomSheet implements NotificationCenter.NotificationCenterDelegate {

    private static final int EMBER = 0xffff7a2b;
    private static final int GOLD = 0xffffd98a;

    private final ButtonWithCounterView mainButton;
    private final ButtonWithCounterView secondButton;
    private final ProgressView progressView;
    private final TextView statusView;

    private boolean wasDownloading;
    private boolean canceled;
    private boolean failed;

    public QuazixUpdateSheet(Context context, BetaUpdate update) {
        super(context, false);

        final boolean rtl = Quazix.isHebrew();
        final int start = rtl ? Gravity.RIGHT : Gravity.LEFT;

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(20), dp(20), dp(12));

        TextView chip = text(context, 12, EMBER, true);
        chip.setText(Quazix.text("עדכון לאפליקציה", "App update"));
        chip.setBackground(Theme.createRoundRectDrawable(dp(14), 0x24ff7a2b));
        chip.setPadding(dp(12), dp(5), dp(12), dp(5));
        root.addView(chip, LayoutHelper.createLinear(LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));

        root.addView(new RingsView(context), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 132, 0f, 8f, 0f, 4f));

        TextView title = text(context, 22, Theme.getColor(Theme.key_dialogTextBlack), true);
        title.setText(Quazix.text("גרסה חדשה של QUAZIX", "A new version of QUAZIX"));
        title.setGravity(Gravity.CENTER);
        root.addView(title, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT));

        TextView calm = text(context, 14, Theme.getColor(Theme.key_dialogTextGray3), false);
        calm.setText(Quazix.text("הצ'אטים, החשבונות וההגדרות נשמרים", "Your chats, accounts and settings stay"));
        calm.setGravity(Gravity.CENTER);
        root.addView(calm, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 4f, 0f, 0f));

        TextView facts = text(context, 13, Theme.getColor(Theme.key_dialogTextBlack), true);
        final StringBuilder line = new StringBuilder(update.version);
        if (Quazix.updateSize > 0) {
            line.append("   •   ").append(String.format(Locale.US, "%.0f MB", Quazix.updateSize / 1024f / 1024f));
        }
        facts.setText(line);
        facts.setGravity(Gravity.CENTER);
        root.addView(facts, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 10f, 0f, 0f));

        if (!TextUtils.isEmpty(update.changelog)) {
            TextView header = text(context, 15, Theme.getColor(Theme.key_dialogTextBlack), true);
            header.setText(Quazix.text("מה חדש", "What's new"));
            header.setGravity(start);
            root.addView(header, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 18f, 0f, 2f));
            int shown = 0;
            for (String note : update.changelog.split("\n")) {
                if (TextUtils.isEmpty(note.trim()) || ++shown > 6) {
                    continue;
                }
                root.addView(new NoteView(context, note.trim(), rtl), LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 7f, 0f, 0f));
            }
        }

        progressView = new ProgressView(context, rtl);
        root.addView(progressView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 6, 0f, 20f, 0f, 0f));

        statusView = text(context, 13, Theme.getColor(Theme.key_dialogTextGray3), false);
        statusView.setGravity(Gravity.CENTER);
        root.addView(statusView, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, 0f, 8f, 0f, 0f));

        mainButton = new ButtonWithCounterView(context, null);
        mainButton.setOnClickListener(v -> onMainClick());
        root.addView(mainButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0f, 16f, 0f, 0f));

        secondButton = new ButtonWithCounterView(context, false, null);
        secondButton.setOnClickListener(v -> {
            if (failed) {
                Browser.openUrl(getContext(), Quazix.DOWNLOAD_URL);
            }
            dismiss();
        });
        root.addView(secondButton, LayoutHelper.createLinear(LayoutHelper.MATCH_PARENT, 48, 0f, 4f, 0f, 0f));

        NestedScrollView scroll = new NestedScrollView(context);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root, LayoutHelper.createScroll(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT, Gravity.LEFT | Gravity.TOP));
        setCustomView(scroll);
        scroll.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                NotificationCenter.getGlobalInstance().addObserver(QuazixUpdateSheet.this, NotificationCenter.appUpdateLoading);
                NotificationCenter.getGlobalInstance().addObserver(QuazixUpdateSheet.this, NotificationCenter.appUpdateAvailable);
                refresh();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                NotificationCenter.getGlobalInstance().removeObserver(QuazixUpdateSheet.this, NotificationCenter.appUpdateLoading);
                NotificationCenter.getGlobalInstance().removeObserver(QuazixUpdateSheet.this, NotificationCenter.appUpdateAvailable);
            }
        });
        refresh();
    }

    private static TextView text(Context context, int size, int color, boolean bold) {
        TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(AndroidUtilities.bold());
        }
        return view;
    }

    private void onMainClick() {
        final ApplicationLoader app = ApplicationLoader.applicationLoaderInstance;
        final File file = app.getDownloadedUpdateFile();
        if (file != null) {
            final Activity activity = AndroidUtilities.findActivity(getContext());
            if (activity != null) {
                // asks for the "install unknown apps" permission by itself when it is missing
                AndroidUtilities.openForView(file, "QUAZIX.apk", "application/vnd.android.package-archive", activity, null, false);
            }
        } else if (app.isDownloadingUpdate()) {
            canceled = true;
            app.cancelDownloadingUpdate();
        } else {
            failed = false;
            canceled = false;
            app.downloadUpdate();
        }
        refresh();
    }

    private void refresh() {
        final ApplicationLoader app = ApplicationLoader.applicationLoaderInstance;
        final boolean ready = app.getDownloadedUpdateFile() != null;
        final boolean loading = !ready && app.isDownloadingUpdate();
        if (wasDownloading && !loading && !ready && !canceled) {
            failed = true;
        }
        wasDownloading = loading;

        final int percent = Math.round(app.getDownloadingUpdateProgress() * 100);
        progressView.setVisibility(loading || ready ? View.VISIBLE : View.GONE);
        progressView.setProgress(ready ? 1f : app.getDownloadingUpdateProgress());
        statusView.setVisibility(loading || ready || failed ? View.VISIBLE : View.GONE);
        if (ready) {
            statusView.setText(Quazix.text("ההורדה הסתיימה", "Download complete"));
            mainButton.setText(Quazix.text("התקנה", "Install"), false);
        } else if (loading) {
            statusView.setText(Quazix.text("מוריד " + percent + "%", "Downloading " + percent + "%"));
            mainButton.setText(Quazix.text("עצירת ההורדה", "Stop the download"), false);
        } else if (failed) {
            statusView.setText(Quazix.text("ההורדה נעצרה. כדאי לבדוק את החיבור לאינטרנט.", "The download stopped. Check your internet connection."));
            mainButton.setText(Quazix.text("לנסות שוב", "Try again"), false);
        } else {
            mainButton.setText(Quazix.text("עדכון עכשיו", "Update now"), false);
        }
        secondButton.setText(failed && !loading && !ready ? Quazix.text("הורדה בדפדפן", "Download in the browser") : Quazix.text("אחר כך", "Later"), false);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.appUpdateLoading || id == NotificationCenter.appUpdateAvailable) {
            refresh();
        }
    }

    /** The QUAZIX mark with rings that spread out from it. */
    private static class RingsView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Drawable mark;
        private final long started = System.currentTimeMillis();

        RingsView(Context context) {
            super(context);
            mark = context.getResources().getDrawable(R.drawable.quazix_mark);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1.5f));
            paint.setColor(EMBER);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float cx = getWidth() / 2f, cy = getHeight() / 2f;
            final float phase = ((System.currentTimeMillis() - started) % 3600) / 3600f;
            for (int i = 0; i < 3; i++) {
                final float t = (phase + i / 3f) % 1f;
                paint.setAlpha((int) (90 * (1f - t)));
                canvas.drawCircle(cx, cy, dp(34) + t * dp(34), paint);
            }
            final int half = dp(56);
            mark.setBounds((int) cx - half, (int) cy - half, (int) cx + half, (int) cy + half);
            mark.draw(canvas);
            postInvalidateOnAnimation();
        }
    }

    /** One "what's new" line with a check mark on its leading side. */
    private static class NoteView extends LinearLayout {
        NoteView(Context context, String note, boolean rtl) {
            super(context);
            setOrientation(HORIZONTAL);
            final View check = new View(context) {
                private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                private final Path path = new Path();

                @Override
                protected void onDraw(Canvas canvas) {
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(dp(2));
                    paint.setStrokeCap(Paint.Cap.ROUND);
                    paint.setStrokeJoin(Paint.Join.ROUND);
                    paint.setColor(EMBER);
                    path.rewind();
                    path.moveTo(dp(3), dp(10));
                    path.lineTo(dp(7), dp(14));
                    path.lineTo(dp(15), dp(5));
                    canvas.drawPath(path, paint);
                }
            };
            final TextView label = text(context, 14, Theme.getColor(Theme.key_dialogTextBlack), false);
            label.setText(note);
            label.setGravity(rtl ? Gravity.RIGHT : Gravity.LEFT);
            if (rtl) {
                addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
                addView(check, LayoutHelper.createLinear(18, 18, 0f, 8, 0, 0, 0));
            } else {
                addView(check, LayoutHelper.createLinear(18, 18, 0f, 0, 0, 8, 0));
                addView(label, LayoutHelper.createLinear(0, LayoutHelper.WRAP_CONTENT, 1f));
            }
        }
    }

    private static class ProgressView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final boolean rtl;
        private float progress;

        ProgressView(Context context, boolean rtl) {
            super(context);
            this.rtl = rtl;
        }

        void setProgress(float value) {
            progress = Math.max(0f, Math.min(1f, value));
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            paint.setShader(new LinearGradient(0, 0, w, 0, rtl ? GOLD : EMBER, rtl ? EMBER : GOLD, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            final float r = getHeight() / 2f;
            rect.set(0, 0, getWidth(), getHeight());
            paint.setAlpha(45);
            canvas.drawRoundRect(rect, r, r, paint);
            final float w = Math.max(getHeight(), getWidth() * progress);
            rect.set(rtl ? getWidth() - w : 0, 0, rtl ? getWidth() : w, getHeight());
            paint.setAlpha(255);
            canvas.drawRoundRect(rect, r, r, paint);
        }
    }
}
