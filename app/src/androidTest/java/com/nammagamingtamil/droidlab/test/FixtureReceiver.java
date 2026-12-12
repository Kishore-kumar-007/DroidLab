package com.nammagamingtamil.droidlab.test;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Process;
import android.provider.DocumentsContract;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/** Test APK only. Accept exactly the three-byte fixture from a synthetic SAF tree. */
public final class FixtureReceiver extends Activity {
    private static final String TARGET = "com.nammagamingtamil.droidlab";
    private static final String SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        TextView result = new TextView(this);
        result.setPadding(32, 32, 32, 32);
        result.setText(R.string.fixture_receiver_wait);
        setContentView(result);
        Intent intent = getIntent();
        new Thread(() -> {
            String message = getString(R.string.fixture_receiver_failed);
            try {
                if (validFixture(intent)) {
                    message = getString(R.string.fixture_receiver_success, intent.getAction(), SHA256);
                }
            } catch (IOException | RuntimeException | NoSuchAlgorithmException | PackageManager.NameNotFoundException ignored) {
                // Only the pass/fail state is shown. No URI or file bytes are logged.
            }
            final String status = message;
            runOnUiThread(() -> result.setText(status));
        }, "filelab-fixture-reader").start();
    }

    @SuppressWarnings("deprecation")
    private boolean validFixture(Intent intent)
            throws IOException, NoSuchAlgorithmException, PackageManager.NameNotFoundException {
        Uri uri;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) {
            uri = intent.getData();
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
            uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        } else {
            return false;
        }
        if (uri == null || !"content".equals(uri.getScheme()) ||
                !"com.android.externalstorage.documents".equals(uri.getAuthority()) ||
                !DocumentsContract.getDocumentId(uri).matches(
                    "primary:Documents/DroidLab-Synthetic-[A-Za-z0-9-]+/fixture-abc\\.txt") ||
                getPackageManager().getApplicationInfo(TARGET, 0).uid == Process.myUid()) {
            return false;
        }
        byte[] fixture = new byte[3];
        try (InputStream stream = getContentResolver().openInputStream(uri)) {
            if (stream == null) return false;
            for (int i = 0; i < fixture.length; i++) {
                int value = stream.read();
                if (value < 0) return false;
                fixture[i] = (byte) value;
            }
            if (stream.read() != -1) return false;
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(fixture)) {
            hex.append(String.format(Locale.ROOT, "%02x", b & 255));
        }
        return SHA256.contentEquals(hex);
    }
}
