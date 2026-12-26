package org.telegram.messenger;

import android.app.Activity;
import android.content.Context;
import android.os.Build;
import android.text.TextUtils;
import android.view.ViewGroup;

import org.telegram.messenger.regular.BuildConfig;
import org.telegram.quazix.Quazix;
import org.telegram.quazix.QuazixUpdateSheet;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.UpdateLayout;
import org.telegram.ui.IUpdateLayout;

import java.io.File;

public class ApplicationLoaderImpl extends ApplicationLoader {

    @Override
    protected String onGetApplicationId() {
        return BuildConfig.APPLICATION_ID;
    }

    @Override
    public boolean checkApkInstallPermissions(final Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ApplicationLoader.applicationContext.getPackageManager().canRequestPackageInstalls()) {
            AlertsCreator.createApkRestrictedDialog(context, null).show();
            return false;
        }
        return true;
    }

    // QUAZIX updates come from the project's GitHub releases, never from Telegram's own update channel

    @Override
    public boolean isCustomUpdate() {
        return !TextUtils.isEmpty(Quazix.UPDATE_URL);
    }

    @Override
    public BetaUpdate getUpdate() {
        return isCustomUpdate() ? BetaUpdaterController.getInstance().getUpdate() : null;
    }

    @Override
    public void checkUpdate(boolean force, Runnable whenDone) {
        if (isCustomUpdate()) {
            BetaUpdaterController.getInstance().checkForUpdate(force, whenDone);
        }
    }

    @Override
    public void downloadUpdate() {
        if (isCustomUpdate()) {
            BetaUpdaterController.getInstance().downloadUpdate();
        }
    }

    @Override
    public void cancelDownloadingUpdate() {
        if (isCustomUpdate()) {
            BetaUpdaterController.getInstance().cancelDownloadingUpdate();
        }
    }

    @Override
    public boolean isDownloadingUpdate() {
        return isCustomUpdate() && BetaUpdaterController.getInstance().isDownloading();
    }

    @Override
    public float getDownloadingUpdateProgress() {
        return isCustomUpdate() ? BetaUpdaterController.getInstance().getDownloadingProgress() : 0;
    }

    @Override
    public File getDownloadedUpdateFile() {
        return isCustomUpdate() ? BetaUpdaterController.getInstance().getDownloadedFile() : null;
    }

    @Override
    public IUpdateLayout takeUpdateLayout(Activity activity, ViewGroup sideMenuContainer) {
        return isCustomUpdate() ? new UpdateLayout(activity, sideMenuContainer) : null;
    }

    @Override
    public boolean showCustomUpdateAppPopup(Context context, BetaUpdate update, int account) {
        try {
            new QuazixUpdateSheet(context, update).show();
        } catch (Exception e) {
            FileLog.e(e);
        }
        return true;
    }
}
