package com.gitlab.pdftk_java.pdf;

import java.io.IOException;
import java.util.ArrayList;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PRStream;

public class PdfStreamUtils {

    // Mirrors PRStream.filtersAreKnown() from the internal patched copy.
    // Returns true if we know how to apply all stream filters (and there are no
    // DECODEPARMS which can cause predictor bugs - see Debian bug 787030).
    public static boolean filtersAreKnown(PRStream stream) {
        if (stream.contains(PdfName.DECODEPARMS)) {
            return false;
        }
        PdfObject filter = PdfReader.getPdfObjectRelease(stream.get(PdfName.FILTER));
        ArrayList<PdfObject> filters = new ArrayList<>();
        if (filter != null) {
            if (filter.isName()) {
                filters.add(filter);
            } else if (filter.isArray()) {
                filters = new ArrayList<>(((PdfArray) filter).getElements());
            }
        }
        for (PdfObject f : filters) {
            String name = ((PdfName) PdfReader.getPdfObjectRelease(f)).toString();
            boolean known = name.equals("/FlateDecode") || name.equals("/Fl")
                    || name.equals("/ASCIIHexDecode") || name.equals("/AHx")
                    || name.equals("/ASCII85Decode") || name.equals("/A85")
                    || name.equals("/LZWDecode");
            if (!known) return false;
        }
        return true;
    }

    // Pre-processes all streams in a PdfReader before writing.
    // When uncompress=true: decodes streams to raw bytes.
    // When compress=true: decodes then re-encodes with FlateDecode.
    public static void processAllStreams(PdfReader reader, boolean uncompress, boolean compress) {
        if (!uncompress && !compress) return;
        for (int i = 1; i < reader.getXrefSize(); i++) {
            PdfObject obj = reader.getPdfObject(i);
            if (obj instanceof PRStream) {
                PRStream stream = (PRStream) obj;
                if (filtersAreKnown(stream)) {
                    try {
                        byte[] data = PdfReader.getStreamBytes(stream);
                        stream.setData(data, compress);
                    } catch (IOException e) {
                        System.err.println("Warning: failed to read stream data. Corrupt input.");
                    }
                }
            }
        }
    }
}
