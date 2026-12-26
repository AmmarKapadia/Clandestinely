package com.example.clandestinely.ui.common;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.example.clandestinely.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Location permission steps shared by the Report form and the Route screen's "My location". */
public final class PreciseLocation {

    /**
     * Precise and approximate must be asked for together: some Android 12 phones ignore
     * a request for precise only, so the button would do nothing.
     */
    public static final String[] PERMISSIONS = {
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION};

    private PreciseLocation() {
    }

    public static boolean isAllowed(Context context) {
        return isGranted(context, Manifest.permission.ACCESS_FINE_LOCATION);
    }

    /** True when the user allowed approximate only, which can be off by a few km. */
    public static boolean isOnlyApproximate(Context context) {
        return !isAllowed(context) && isGranted(context, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    /** Call after a refusal. If Android won't show the popup again, offers phone settings instead. */
    public static void offerSettingsIfBlocked(Fragment fragment) {
        if (fragment.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            return;
        }
        Context context = fragment.requireContext();
        new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.location_settings_title)
                .setMessage(R.string.location_settings_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.location_settings_open, (dialog, which) ->
                        context.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.getPackageName(), null))))
                .show();
    }

    private static boolean isGranted(Context context, String permission) {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED;
    }
}
