package com.eternal.minipc;

import android.content.pm.PackageManager;

import com.winlator.MainActivity;
import com.winlator.xenvironment.RootFSInstaller;

/**
 * Android 11+ no longer grants Winlator's legacy shared-storage permissions.
 * Winlator stores its root filesystem in app-private filesDir, so denying those
 * legacy permissions must not close the activity before its first-run setup.
 */
public class WinlatorEntryActivity extends MainActivity {
    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == PERMISSION_WRITE_EXTERNAL_STORAGE_REQUEST_CODE &&
                (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
            RootFSInstaller.installIfNeeded(this);
            return;
        }
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
