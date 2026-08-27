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

package com.gitlab.pdftk_java;

import java.io.FilterInputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Scanner;

import org.apache.commons.text.StringEscapeUtils;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PRIndirectReference;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;

class DataImport {

	static PdfData LoadDataFile(InputStream inputStream) {
		PdfData pdfData = new PdfData();
		InputStream protectedIn = new FilterInputStream(inputStream) {
			@Override
			public void close() {
				// ne rien faire — empêche la fermeture du flux sous-jacent
			}
		};
		try (Scanner ifs = new Scanner(protectedIn)) {

			String buff = "";

			String buffPrev = "";
			int buffPrevLen = 0;

			PdfInfo info = new PdfInfo();
			boolean hasInfo = false;

			PdfBookmark bookmark = new PdfBookmark();
			boolean hasBookmark = false;

			PdfPageLabel pagelabel = new PdfPageLabel();
			boolean hasPagelabel = false;

			PdfPageMedia pagemedia = new PdfPageMedia();
			boolean hasPagemedia = false;

			boolean eof = !ifs.hasNextLine();

			while (!eof) {
				eof = !ifs.hasNextLine();
				if (eof)
					buff = "";
				else
					buff = ifs.nextLine();

				if (eof || buff.startsWith(PdfInfo.BEGIN_MARK) || buff.startsWith(PdfBookmark.BEGIN_MARK)
						|| buff.startsWith(PdfPageLabel.BEGIN_MARK) || buff.startsWith(PdfPageMedia.BEGIN_MARK)
						|| !buffPrev.isEmpty() && !buff.startsWith(buffPrev)) { // start of a new record or end of
																					// file
					// pack data and reset

					if (hasInfo) {
						if (info.valid()) {
							pdfData.info.add(info);
						} else { // warning
							System.err.println("pdftk Warning: data info record not valid -- skipped; data:");
							System.err.print(info);
						}
					} else if (hasBookmark) {
						if (bookmark.valid()) {
							pdfData.bookmarks.add(bookmark);
						} else { // warning
							System.err.println("pdftk Warning: data bookmark record not valid -- skipped; data:");
							System.err.print(bookmark);
						}
					} else if (hasPagelabel) {
						if (pagelabel.valid()) {
							pdfData.pageLabels.add(pagelabel);
						} else { // warning
							System.err.println("pdftk Warning: page label record not valid -- skipped; data:");
							System.err.print(pagelabel);
						}
					} else if (hasPagemedia) {
						if (pagemedia.valid()) {
							pdfData.pageMedia.add(pagemedia);
						} else { // warning
							System.err.println("pdftk Warning: page media record not valid -- skipped; data:");
							System.err.print(pagemedia);
						}
					}

					// reset
					buffPrev = "";
					buffPrevLen = 0;
					//
					info = new PdfInfo();
					hasInfo = false;
					//
					bookmark = new PdfBookmark();
					hasBookmark = false;
					//
					pagelabel = new PdfPageLabel();
					hasPagelabel = false;
					//
					pagemedia = new PdfPageMedia();
					hasPagemedia = false;
				}

				// whitespace or comment; skip
				if (buff.isEmpty() || buff.startsWith("#")) {
					continue;
				}

				// info record
				else if (buff.startsWith(PdfInfo.PREFIX)) {
					buffPrevLen = PdfInfo.PREFIX.length();
					hasInfo = true;

					if (buff.startsWith(PdfInfo.BEGIN_MARK) || info.loadKey(buff) || info.loadValue(buff)) {
						// success
					} else { // warning
						System.err.println("pdftk Warning: unexpected Info case in LoadDataFile(); continuing");
					}
				}

				// bookmark record
				else if (buff.startsWith(PdfBookmark.PREFIX)) {
					buffPrevLen = PdfBookmark.PREFIX.length();
					hasBookmark = true;

					if (buff.startsWith(PdfBookmark.BEGIN_MARK) || bookmark.loadTitle(buff) || bookmark.loadLevel(buff)
							|| bookmark.loadPageNum(buff)) {
						// success
					} else { // warning
						System.err.println("pdftk Warning: unexpected Bookmark case in LoadDataFile(); continuing");
					}
				}

				// page label record
				else if (buff.startsWith(PdfPageLabel.PREFIX)) {
					buffPrevLen = PdfPageLabel.PREFIX.length();
					hasPagelabel = true;

					if (buff.startsWith(PdfPageLabel.BEGIN_MARK) || pagelabel.loadNewIndex(buff)
							|| pagelabel.loadStart(buff) || pagelabel.loadPrefix(buff)
							|| pagelabel.loadNumStyle(buff)) {
						// success
					} else { // warning
						System.err.println("pdftk Warning: unexpected PageLabel case in LoadDataFile(); continuing");
					}
				}

				// page media record
				else if (buff.startsWith(PdfPageMedia.PREFIX)) {
					buffPrevLen = PdfPageMedia.PREFIX.length();
					hasPagemedia = true;

					if (buff.startsWith(PdfPageMedia.BEGIN_MARK) || pagemedia.loadNumber(buff)
							|| pagemedia.loadRotation(buff) || pagemedia.loadRect(buff)
							|| pagemedia.loadDimensions(buff) || pagemedia.loadCrop(buff)) {
						// success
					} else { // warning
						System.err.println("pdftk Warning: unexpected PageMedia case in LoadDataFile(); continuing");
					}
				}

				// pdf id
				else if (buff.startsWith(PdfData.PREFIX)) {
					buffPrevLen = 0; // not a record

					if (pdfData.loadID0(buff) || pdfData.loadID1(buff)) {
						// success
					} else { // warning
						System.err.println("pdftk Warning: unexpected PdfID case in LoadDataFile(); continuing");
					}
				}

				// number of pages
				else if (pdfData.loadNumPages(buff)) {
					buffPrevLen = 0; // not a record
				} else { // warning
					System.err.println("pdftk Warning: unexpected case 1 in LoadDataFile(); continuing");
				}

				buffPrev = buff.substring(0, buffPrevLen);
			}

			if (buffPrevLen != 0) { // warning; some incomplete record hasn't been packed
				System.err.println("pdftk Warning in LoadDataFile(): incomplete record;");
			}

			return pdfData;
		}
	}

	static PdfArray toPdfArray(Rectangle r) {
		if (r == null)
			return new PdfArray();
		return new PdfArray(new float[] { r.getLeft(), r.getBottom(), r.getRight(), r.getTop() });
	}

	static class HashMapMutable {
		HashMap<String, String> dict;
	}

	static boolean UpdateInfo(PdfReader reader, HashMapMutable infoPm, InputStream ifs, boolean utf8) {
		boolean retVal = true;

		PdfData pdfData = LoadDataFile(ifs);
		if (pdfData == null) { // error
			System.err.println("pdftk Error in UpdateInfo(): LoadDataFile() failure;");
			return false;
		}

		// trailer data
		PdfDictionary trailer = reader.getTrailer();
		if (trailer != null) {

			PdfObject rootObject = reader.getPdfObject(trailer.get(PdfName.ROOT));
			if (rootObject != null && rootObject.isDictionary()) {
				PdfDictionary root = (PdfDictionary) rootObject;

				// bookmarks
				if (!pdfData.bookmarks.isEmpty()) {

					// build bookmarks
					PdfDictionary outlines = new PdfDictionary(PdfName.OUTLINES);
					if (outlines != null) {
						// Allocate a new indirect reference in the reader's xref table
						PRIndirectReference outlinesRef = reader.addPdfObject(outlines);

						Bookmarks.BuildBookmarks(reader, pdfData.bookmarks.listIterator(), outlines,
								outlinesRef, 0, utf8);

						if (root.contains(PdfName.OUTLINES)) {
							// erase old bookmarks
							PdfObject oldOutlines = reader.getPdfObject(root.get(PdfName.OUTLINES));
							if (oldOutlines != null && oldOutlines.isDictionary()) {
								Bookmarks.RemoveBookmarks(reader, (PdfDictionary) oldOutlines);
							}
						}
						// insert into document
						root.put(PdfName.OUTLINES, outlinesRef);
					}
				}

				// page labels
				if (!pdfData.pageLabels.isEmpty()) {
					PdfDictionary pagelabels = PdfPageLabel.BuildPageLabels(pdfData.pageLabels);
					PRIndirectReference pagelabelsRef = reader.addPdfObject(pagelabels);
					root.put(PdfName.PAGELABELS, pagelabelsRef);
				}

			} else { // error
				System.err.println("pdftk Error in UpdateInfo(): no Root dictionary found;");
				retVal = false;
			}

			// page media
			for (PdfPageMedia pagemedia : pdfData.pageMedia) {
				PdfDictionary page = reader.getPageN(pagemedia.number);
				if (page != null) {
					if (pagemedia.rotation >= 0)
						page.put(PdfName.ROTATE, new PdfNumber(pagemedia.rotation));
					if (pagemedia.rect != null)
						page.put(PdfName.MEDIABOX, toPdfArray(pagemedia.rect));
					if (pagemedia.crop != null)
						page.put(PdfName.CROPBOX, toPdfArray(pagemedia.crop));
				} else {
					System.err.println("pdftk Error in UpdateInfo(): page " + pagemedia.number + " not found;");
					retVal = false;
				}
			}

			// metadata
			if (!pdfData.info.isEmpty()) {
				HashMap<String, String> info = new HashMap<String, String>();

				for (PdfInfo it : pdfData.info) {
					if (it.value.isEmpty()) {
						// An empty string signals deletion
						info.put(it.key, "");
					} else {
						if (utf8) { // UTF-8 encoded input
							// patch by Quentin Godfroy <godfroy@clipper.ens.fr>
							// and Chris Adams <cadams@salk.edu>
							info.put(it.key, it.value);
						} else { // XML entities input
							String jvs = XmlStringToJcharArray(it.value);
							info.put(it.key, jvs);
						}
					}
				}

				infoPm.dict = info;
			}
		} else { // error
			System.err.println("pdftk Error in UpdateInfo(): no document trailer found;");
			retVal = false;
		}

		return retVal;
	}

	static String XmlStringToJcharArray(String jvs) {
		return StringEscapeUtils.unescapeXml(jvs);
	}
}
