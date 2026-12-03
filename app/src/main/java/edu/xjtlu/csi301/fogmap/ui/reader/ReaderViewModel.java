package edu.xjtlu.csi301.fogmap.ui.reader;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Consumer;

public final class ReaderViewModel extends AndroidViewModel {
    record Document(float[] ratios, boolean failed) {
        int count() { return ratios.length; }
    }

    final SavedStateHandle saved;
    final MutableLiveData<Document> document = new MutableLiveData<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<Integer, Bitmap> bitmaps = new LruCache<>(18 * 1024 * 1024) {
        @Override protected int sizeOf(Integer page, Bitmap bitmap) { return bitmap.getAllocationByteCount(); }
    };
    private PdfRenderer renderer;
    private boolean opening;

    public ReaderViewModel(@NonNull Application app, SavedStateHandle saved) {
        super(app);
        this.saved = saved;
    }

    void open(CourseData course, CourseData.Material material) {
        Document current = document.getValue();
        if (opening || (current != null && !current.failed())) return;
        opening = true;
        executor.execute(() -> {
            Document result;
            try {
                closeRenderer();
                File file = prepare(course, material);
                ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                try {
                    renderer = new PdfRenderer(descriptor);
                } catch (Exception error) {
                    descriptor.close();
                    // A failed open can leave a damaged cached copy. Retry will extract the asset again.
                    file.delete();
                    throw error;
                }
                float[] ratios = new float[renderer.getPageCount()];
                if (ratios.length == 0) throw new IOException("PDF contains no pages");
                for (int i = 0; i < ratios.length; i++) {
                    try (PdfRenderer.Page page = renderer.openPage(i)) {
                        ratios[i] = (float)page.getHeight() / page.getWidth();
                    }
                }
                result = new Document(ratios, false);
            } catch (Exception error) {
                closeRenderer();
                result = new Document(new float[0], true);
            }
            Document opened = result;
            main.post(() -> {
                opening = false;
                if (!executor.isShutdown()) document.setValue(opened);
            });
        });
    }

    private File prepare(CourseData course, CourseData.Material material) throws IOException {
        File dir = new File(getApplication().getCacheDir(), "pdf");
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("PDF cache unavailable");
        File file = new File(dir, material.sha256 + ".pdf");
        if (file.exists()) return file;
        File temp = File.createTempFile("extract-", ".part", dir);
        try (var source = getApplication().getAssets().open(course.assetBase + "/" + material.pdfPath)) {
            Files.copy(source, temp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            temp.delete();
        }
        return file;
    }

    Future<?> render(int number, Consumer<Bitmap> ready) {
        return executor.submit(() -> {
            Bitmap bitmap = bitmaps.get(number);
            if (bitmap == null && renderer != null) {
                // Course references are one-based. PdfRenderer pages are zero-based.
                try (PdfRenderer.Page page = renderer.openPage(number - 1)) {
                    float scale = Math.min(2.5f, 1800f / Math.max(page.getWidth(), page.getHeight()));
                    bitmap = Bitmap.createBitmap(Math.max(1, Math.round(page.getWidth() * scale)),
                            Math.max(1, Math.round(page.getHeight() * scale)), Bitmap.Config.ARGB_8888);
                    bitmap.eraseColor(Color.WHITE);
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    bitmaps.put(number, bitmap);
                } catch (Exception error) {
                    bitmap = null;
                }
            }
            Bitmap result = bitmap;
            main.post(() -> { if (!executor.isShutdown()) ready.accept(result); });
        });
    }

    private void closeRenderer() {
        if (renderer == null) return;
        renderer.close();
        renderer = null;
    }

    @Override protected void onCleared() {
        executor.execute(this::closeRenderer);
        executor.shutdown();
        bitmaps.evictAll();
    }
}
