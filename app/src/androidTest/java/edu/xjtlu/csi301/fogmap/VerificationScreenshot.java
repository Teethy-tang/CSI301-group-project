package edu.xjtlu.csi301.fogmap;

import android.graphics.Bitmap;
import android.os.SystemClock;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.assertNotNull;

final class VerificationScreenshot {
    private VerificationScreenshot() {}

    static void save(String name) throws Exception {
        var instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.waitForIdleSync();
        var automation = instrumentation.getUiAutomation();
        Bitmap screenshot = automation.takeScreenshot();
        // During rotation the old surface can disappear before the replacement frame is ready.
        for (int attempt = 0; screenshot == null && attempt < 10; attempt++) {
            SystemClock.sleep(120);
            screenshot = automation.takeScreenshot();
        }
        assertNotNull("Could not capture " + name, screenshot);
        File directory = new File(instrumentation.getTargetContext().getExternalFilesDir(null), "verification");
        directory.mkdirs();
        try (var output = new FileOutputStream(new File(directory, name + ".png"))) {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, output);
        } finally {
            screenshot.recycle();
        }
    }
}
