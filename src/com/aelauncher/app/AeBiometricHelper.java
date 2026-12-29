package com.aelauncher.app;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.widget.Toast;

import com.android.launcher3.R;

/**
 * Pure Android SDK biometric / device credential prompt helper.
 * Uses zero third-party libraries.
 */
public final class AeBiometricHelper {

    private AeBiometricHelper() {
    }

    public static void authenticate(Activity activity, String title, Runnable onSuccess) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        KeyguardManager km = (KeyguardManager) activity.getSystemService(Context.KEYGUARD_SERVICE);
        if (km == null || !km.isDeviceSecure()) {
            // No screen lock configured — let the user proceed rather than trapping them.
            onSuccess.run();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity)
                        .setTitle(title != null ? title : activity.getString(R.string.ae_biometric_title))
                        .setSubtitle(activity.getString(R.string.ae_biometric_subtitle));
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_WEAK
                                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
                } else {
                    builder.setNegativeButton(activity.getString(android.R.string.cancel),
                            activity.getMainExecutor(), (d, w) -> {});
                }
                BiometricPrompt prompt = builder.build();
                CancellationSignal signal = new CancellationSignal();
                prompt.authenticate(signal, activity.getMainExecutor(),
                        new BiometricPrompt.AuthenticationCallback() {
                            @Override
                            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                                onSuccess.run();
                            }

                            @Override
                            public void onAuthenticationError(int errorCode, CharSequence errString) {
                                if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                                        && errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                                        && errString != null) {
                                    Toast.makeText(activity, errString, Toast.LENGTH_SHORT).show();
                                }
                            }
                        });
                return;
            } catch (Throwable ignored) {
            }
        }
        onSuccess.run();
    }
}
