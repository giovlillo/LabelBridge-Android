package it.labelbridge.android;

import android.os.*;
import android.print.*;
import java.io.*;
import java.util.concurrent.*;

/** Sends the original PDF to Android's spooler; never opens a Zebra connection.
 * Like AOSP PrintFileDocumentAdapter, supplies the full PDF and reports ALL_PAGES
 * so the spooler can apply the user's page selection without rasterizing the file.
 */
final class A4PdfAdapter extends PrintDocumentAdapter {
    private final File file;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    A4PdfAdapter(File file) { this.file = file; }

    static boolean isPdf(byte[] bytes) {
        return bytes != null && bytes.length >= 5 && bytes[0] == '%' && bytes[1] == 'P'
                && bytes[2] == 'D' && bytes[3] == 'F' && bytes[4] == '-';
    }
    @Override public void onLayout(PrintAttributes oldAttributes, PrintAttributes newAttributes,
                                   CancellationSignal cancellation, LayoutResultCallback callback, Bundle extras) {
        if (cancellation.isCanceled()) { callback.onLayoutCancelled(); return; }
        if (!file.isFile()) { callback.onLayoutFailed("Documento non più disponibile. Genera nuovamente la distinta."); return; }
        PrintDocumentInfo info = new PrintDocumentInfo.Builder(file.getName())
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN).build();
        callback.onLayoutFinished(info, false);
    }
    void copyTo(OutputStream out, CancellationSignal cancellation) throws IOException {
        cancellation.throwIfCanceled();
        try (InputStream in = new FileInputStream(file)) {
            byte[] buffer = new byte[8192]; int count;
            while ((count = in.read(buffer)) != -1) { cancellation.throwIfCanceled(); out.write(buffer, 0, count); }
        }
        cancellation.throwIfCanceled();
    }
    @Override public void onWrite(PageRange[] pages, ParcelFileDescriptor destination,
                                  CancellationSignal cancellation, WriteResultCallback callback) {
        worker.execute(() -> {
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(destination)) {
                copyTo(out, cancellation);
                main.post(() -> { if (cancellation.isCanceled()) callback.onWriteCancelled();
                    else callback.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES}); });
            } catch (OperationCanceledException e) { main.post(callback::onWriteCancelled); }
            catch (IOException e) { main.post(() -> callback.onWriteFailed("Impossibile preparare il PDF per la stampa.")); }
        });
    }
    @Override public void onFinish() { worker.shutdown(); }
}
