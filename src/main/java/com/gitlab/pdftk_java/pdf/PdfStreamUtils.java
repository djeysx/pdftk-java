/*
 *   This file is part of the pdftk port to java
 *
 *   Copyright (c) Jerome Genetay 2026 - https://gitlab.com/djeysx/pdftk-java
 *   Copyright (c) Marc Vinyals 2017-2023 - https://gitlab.com/pdftk-java/pdftk
 *
 *   The program is a java port of PDFtk, the PDF Toolkit
 *   Copyright (c) 2003-2013 Steward and Lee, LLC
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU General Public License as published by
 *   the Free Software Foundation, either version 2 of the License, or
 *   (at your option) any later version.
 *
 *   The program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU General Public License
 *   along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.gitlab.pdftk_java.pdf;

import java.io.IOException;
import java.util.ArrayList;

import org.openpdf.text.pdf.PRStream;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;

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
			boolean known = name.equals("/FlateDecode") || name.equals("/Fl") || name.equals("/ASCIIHexDecode")
					|| name.equals("/AHx") || name.equals("/ASCII85Decode") || name.equals("/A85")
					|| name.equals("/LZWDecode");
			if (!known)
				return false;
		}
		return true;
	}

	// Pre-processes all streams in a PdfReader before writing.
	// When uncompress=true: decodes streams to raw bytes.
	// When compress=true: decodes then re-encodes with FlateDecode.
	public static void processAllStreams(PdfReader reader, boolean uncompress, boolean compress) {
		if (!uncompress && !compress)
			return;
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
