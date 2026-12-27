package android.print;

import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.util.function.Consumer;

/**
 * Writes a print adapter straight to a PDF file, without the print dialog. It has to live in this
 * package because the two callback classes only have package-private constructors.
 */
public final class PagePdf {
    private PagePdf() {}

    public static void write(final PrintDocumentAdapter adapter, final File file, final Consumer<Boolean> done) {
        final PrintAttributes attributes = new PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setResolution(new PrintAttributes.Resolution("pdf", "pdf", 600, 600))
                .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                .build();
        adapter.onStart();
        adapter.onLayout(null, attributes, new CancellationSignal(), new PrintDocumentAdapter.LayoutResultCallback() {
            @Override
            public void onLayoutFinished(PrintDocumentInfo info, boolean changed) {
                try {
                    final ParcelFileDescriptor out = ParcelFileDescriptor.open(file,
                            ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE | ParcelFileDescriptor.MODE_READ_WRITE);
                    adapter.onWrite(new PageRange[]{PageRange.ALL_PAGES}, out, new CancellationSignal(),
                            new PrintDocumentAdapter.WriteResultCallback() {
                                @Override
                                public void onWriteFinished(PageRange[] pages) {
                                    close(out);
                                    done.accept(true);
                                }

                                @Override
                                public void onWriteFailed(CharSequence error) {
                                    close(out);
                                    done.accept(false);
                                }
                            });
                } catch (Exception e) {
                    done.accept(false);
                }
            }

            @Override
            public void onLayoutFailed(CharSequence error) {
                done.accept(false);
            }
        }, null);
    }

    private static void close(ParcelFileDescriptor out) {
        try {
            out.close();
        } catch (Exception ignored) {
        }
    }
}
