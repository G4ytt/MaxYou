package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

/** Manual, optional external link. No account data, analytics or in-app payment flow. */
final class SupportLink {
    private static final String URL = "https://dalink.to/maxyou";
    private SupportLink() {}

    static void open(Activity host) {
        Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(URL)).addCategory(Intent.CATEGORY_BROWSABLE);
        // Resolve a general browser, not a deep-link handler registered for this particular domain.
        view.setSelector(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER));
        try {
            host.startActivity(view);
        } catch (ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(host, "Не удалось открыть браузер.", Toast.LENGTH_SHORT).show();
        }
    }
}
