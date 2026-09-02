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

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.PdfCopy;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfImportedPage;
import org.openpdf.text.pdf.PdfIndirectReference;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfWriter;

import com.gitlab.pdftk_java.pdf.PdfCopyWithFileId;

class Cat {

	TK_Session session;
	String outputFilename;
	ArrayList<InputPdf> inputPdf;
	ArrayList<ArrayList<PageRef>> pageSeq;
	boolean outputKeepFirstId;
	boolean outputKeepFinalId;

	Cat(TK_Session session) {
		this.session = session;
		outputFilename = session.outputFilename;
		inputPdf = session.inputPdf;
		pageSeq = session.pageSeq;
		outputKeepFirstId = session.outputKeepFirstId;
		outputKeepFinalId = session.outputKeepFinalId;
	}

	static String GetPdfVersionString(PdfObject version) {
		String versionCc = PdfWriter.VERSION_1_4; // default

		if (version == null)
			return versionCc;

		if (!version.isName()) {
			try {
				version = new PdfName(version.toString());
			} catch (IllegalArgumentException e) { // name too long (> 127 chars)
				return versionCc;
			}
		}

		if (version.equals(PdfWriter.PDF_VERSION_1_4))
			versionCc = PdfWriter.VERSION_1_4;
		else if (version.equals(PdfWriter.PDF_VERSION_1_5))
			versionCc = PdfWriter.VERSION_1_5;
		else if (version.equals(PdfWriter.PDF_VERSION_1_6))
			versionCc = PdfWriter.VERSION_1_6;
		else if (version.equals(PdfWriter.PDF_VERSION_1_7))
			versionCc = PdfWriter.VERSION_1_7;
		else if (version.equals(PdfWriter.PDF_VERSION_1_3))
			versionCc = PdfWriter.VERSION_1_3;
		else if (version.equals(PdfWriter.PDF_VERSION_1_2))
			versionCc = PdfWriter.VERSION_1_2;

		return versionCc;
	}

	ErrorCode createOutputPage(PdfCopy writer, PageRef pageRef, int outputPageCount) {
		ErrorCode retVal = ErrorCode.NO_ERROR;

		// get the reader associated with this page ref.
		if (pageRef.inputPdfIndex < inputPdf.size()) {
			InputPdf pagePdf = inputPdf.get(pageRef.inputPdfIndex);

			if (session.verboseReporting) {
				System.out.print("   Adding page " + pageRef.pageNum + " X" + pageRef.pageRot + "X "); // DF
																												// rotate
				System.out.println(" from " + pagePdf.filename);
			}

			// take the first, associated reader and then disassociate
			PdfReader inputReader = null;
			for (InputPdf.PagesReader mt : pagePdf.readers) {
				if (mt.first.contains(pageRef.pageNum)) { // assoc. found
					inputReader = mt.second;
					mt.first.remove(pageRef.pageNum); // remove this assoc.
					break;
				}
			}

			if (inputReader != null) {

				//
				if (session.outputUncompress) {
					Filter.addMarkToPage(inputReader, pageRef.pageNum, outputPageCount + 1);
				} else if (session.outputCompress) {
					Filter.removeMarkFromPage(inputReader, pageRef.pageNum);
				}

				// DF rotate
				TK_Session.applyRotationToPage(inputReader, pageRef.pageNum, pageRef.pageRot.value,
						pageRef.pageAbs);

				//
				try {
					PdfImportedPage page = writer.getImportedPage(inputReader, pageRef.pageNum);
					try {
						writer.addPage(page);
					} catch (DocumentException e) {
						System.err.print("Internal Error: addPage() failed for: ");
						System.err.println(pageRef.pageNum + " in file: " + pagePdf.filename);
						retVal = ErrorCode.BUG;
					}
				} catch (IOException e) { // error
					System.err.print("Internal Error: getImportedPage() failed for: ");
					System.err.println(pageRef.pageNum + " in file: " + pagePdf.filename);
					retVal = ErrorCode.BUG;
				}
			} else { // error
				System.err.print("Internal Error: no reader found for page: ");
				System.err.println(pageRef.pageNum + " in file: " + pagePdf.filename);
				retVal = ErrorCode.BUG;
			}
		} else { // error
			System.err.println("Internal Error: Unable to find handle in inputPdf.");
			retVal = ErrorCode.BUG;
		}

		return retVal;
	}

	// catenate pages or shuffle pages
	ErrorCode createOutputCat() throws DocumentException, IOException {
		Document outputDoc = new Document();

		OutputStream ofs = Pdftk.getOutputStream(outputFilename, session.askAboutWarnings);

		if (ofs == null) { // file open error
			return ErrorCode.ERROR;
		}
		PdfCopyWithFileId writer = new PdfCopyWithFileId(outputDoc, ofs);

		try {
			return createOutputCatBody(writer, outputDoc);
		} finally {
			outputDoc.close();
			writer.close();
		}
	}

	private ErrorCode createOutputCatBody(PdfCopyWithFileId writer, Document outputDoc)
			throws DocumentException, IOException {
		outputDoc.addCreator(TK_Session.CREATOR);

		session.prepareReaders();
		// update to suit any features that we add, e.g. encryption;
		String maxVersionCc = session.prepareWriter(writer);

		// copy file ID?
		if (outputKeepFirstId || outputKeepFinalId) {
			PdfReader inputReader = outputKeepFirstId ? inputPdf.get(0).readers.get(0).second
					: inputPdf.get(inputPdf.size() - 1).readers.get(0).second;

			PdfDictionary trailer = inputReader.getTrailer();

			PdfObject fileId = PdfReader.getPdfObject(trailer.get(PdfName.ID));
			if (fileId != null && fileId.isArray()) {
				writer.setFileID(fileId);
			}
		}

		// set output PDF version to the max PDF ver of all the input PDFs;
		// also find the maximum extension levels, if present -- this can
		// only be added /after/ opening the document;
		//
		// collected extensions information; uses PdfName::hashCode() for key
		HashMap<PdfName, PdfName> extBaseVersions = new HashMap<PdfName, PdfName>();
		HashMap<PdfName, Integer> extLevels = new HashMap<PdfName, Integer>();
		for (InputPdf it : inputPdf) {
			PdfReader reader = it.readers.get(0).second;

			////
			// PDF version number

			// version in header
			if (maxVersionCc.compareTo(reader.getPdfVersion()) < 0)
				maxVersionCc = reader.getPdfVersion();

			// version override in catalog; used only if greater than header version, per PDF
			// spec;
			PdfDictionary catalog = reader.getCatalog();
			if (catalog.contains(PdfName.VERSION)) {

				PdfObject version = PdfReader.getPdfObject(catalog.get(PdfName.VERSION));
				String versionCc = GetPdfVersionString(version);

				if (maxVersionCc.compareTo(versionCc) < 0)
					maxVersionCc = versionCc;
			}

			////
			// PDF extensions

			if (catalog.contains(PdfName.EXTENSIONS)) {
				PdfObject extensionsObject = PdfReader.getPdfObject(catalog.get(PdfName.EXTENSIONS));
				if (extensionsObject != null && extensionsObject.isDictionary()) {
					PdfDictionary extensions = (PdfDictionary) extensionsObject;

					// iterate over developers
					Set<PdfName> keys = extensions.getKeys();
					for (PdfName kit : keys) {
						// We need to be defensive about object types
						// cf https://gitlab.com/pdftk-java/pdftk/-/issues/127
						PdfName developer = kit;

						PdfObject devExtsObject = PdfReader.getPdfObject(extensions.get(developer));
						if (devExtsObject != null && devExtsObject.isDictionary()) {
							PdfDictionary devExts = (PdfDictionary) devExtsObject;

							if (devExts.contains(PdfName.BASEVERSION)
									&& devExts.contains(PdfName.EXTENSIONLEVEL)) {
								// use the greater base version or the greater extension level

								PdfObject baseVersionObject = PdfReader.getPdfObject(devExts.get(PdfName.BASEVERSION));
								PdfName baseVersion = null;
								if (baseVersionObject.isName()) {
									baseVersion = (PdfName) baseVersionObject;
								} else {
									try {
										baseVersion = new PdfName(baseVersionObject.toString());
									} catch (IllegalArgumentException e) { // name too long (> 127 chars)
										continue;
									}
								}

								PdfObject extLevelObject = PdfReader.getPdfObject(devExts.get(PdfName.EXTENSIONLEVEL));
								Integer extLevelI = null;
								if (extLevelObject.isNumber()) {
									extLevelI = ((PdfNumber) extLevelObject).intValue();
								} else {
									try {
										extLevelI = Integer.valueOf(extLevelObject.toString());
									} catch (NumberFormatException e) {
										continue;
									}
								}

								if (!extBaseVersions.containsKey(developer)
										|| GetPdfVersionString(extBaseVersions.get(developer))
												.compareTo(GetPdfVersionString(baseVersionObject)) < 0) {
									// new developer or greater base version
									extBaseVersions.put(developer, baseVersion);
									extLevels.put(developer, extLevelI);
								} else if (GetPdfVersionString(extBaseVersions.get(developer))
										.equals(GetPdfVersionString(baseVersionObject))
										&& extLevels.get(developer) < extLevelI) {
									// greater extension level for current base version
									extLevels.put(developer, extLevelI);
								}
							}
						}
					}
				}
			}
		}
		// set the pdf version
		writer.setPdfVersion(maxVersionCc);

		// open the doc
		outputDoc.open();

		// copy the Info dictionary metadata from the first input file, so we don't
		// end up with OpenPDF's own default Producer marking
		{
			PdfReader firstReader = inputPdf.get(0).readers.get(0).second;
			PdfObject firstInfoObj = PdfReader.getPdfObject(firstReader.getTrailer().get(PdfName.INFO));
			PdfDictionary writerInfo = writer.getInfo();
			if (writerInfo != null) {
				writerInfo.remove(PdfName.PRODUCER);
				if (firstInfoObj != null && firstInfoObj.isDictionary()) {
					PdfDictionary infoCopy = writer.copyDictionaryPublic((PdfDictionary) firstInfoObj);
					if (infoCopy != null) {
						writerInfo.putAll(infoCopy);
					}
				}
			}
		}

		// set any pdf version extensions we might have found
		if (!extBaseVersions.isEmpty()) {
			PdfDictionary extensionsDict = new PdfDictionary();
			for (Map.Entry<PdfName, PdfName> it : extBaseVersions.entrySet()) {
				PdfDictionary extDict = new PdfDictionary();
				extDict.put(PdfName.BASEVERSION, it.getValue());
				extDict.put(PdfName.EXTENSIONLEVEL, new PdfNumber(extLevels.get(it.getKey())));

				extensionsDict.put(it.getKey(), extDict);
			}

			writer.getExtraCatalog().put(PdfName.EXTENSIONS, extensionsDict);
		}

		if (session.operation == Keyword.SHUFFLE) {
			int maxSeqLength = 0;
			for (ArrayList<PageRef> jt : pageSeq) {
				maxSeqLength = Math.max(maxSeqLength, jt.size());
			}

			int outputPageCount = 0;
			// iterate over ranges
			for (int ii = 0; ii < maxSeqLength; ++ii) {
				// iterate over ranges
				for (ArrayList<PageRef> jt : pageSeq) {
					if (ii < jt.size()) {
						ErrorCode retVal = createOutputPage(writer, jt.get(ii), outputPageCount);
						if (retVal != ErrorCode.NO_ERROR)
							return retVal;
						++outputPageCount;
					}
				}
			}
		} else { // CAT

			int outputPageCount = 0;
			// iterate over page ranges
			for (ArrayList<PageRef> jt : pageSeq) {
				// iterate over pages in page range
				for (PageRef it : jt) {
					ErrorCode retVal = createOutputPage(writer, it, outputPageCount);
					if (retVal != ErrorCode.NO_ERROR)
						return retVal;
					++outputPageCount;
				}
			}

			// first impl added a bookmark for each input PDF and then
			// added any of that PDFs bookmarks under that; now it
			// appends input PDF bookmarks, which is more attractive;
			// OTOH, some folks might want pdftk to add bookmarks for
			// input PDFs, esp if they don't have bookmarks -- TODO
			// but then, it would be nice to allow the user to specify
			// a label -- using the PDF filename is unattractive;
			if (session.catFullPdfs) { // add bookmark info
				// cerr << "cat full pdfs!" << endl; // debug

				PdfDictionary outputOutlines = new PdfDictionary(PdfName.OUTLINES);
				PdfIndirectReference outputOutlinesRef = writer.getPdfIndirectReference();

				PdfDictionary afterChild = null;
				PdfIndirectReference afterChildRef = null;

				int pageCount = 1;
				int numBookmarksTotal = 0;
				/*
				 * used for adding doc bookmarks itext::PdfDictionary* prev_p= 0; itext::PdfIndirectReference*
				 * prev_ref_p= 0;
				 */
				// iterate over page ranges; each full PDF has one page seq in pageSeq;
				// using pageSeq instead of inputPdf, so the doc order is right
				for (ArrayList<PageRef> jt : pageSeq) {
					PdfReader reader = inputPdf.get(jt.get(0).inputPdfIndex).readers.get(0).second;
					long readerPageCount = inputPdf.get(jt.get(0).inputPdfIndex).numPages;

					/*
					 * used for adding doc bookmarks itext::PdfDictionary* item_p= new itext::PdfDictionary();
					 * itext::PdfIndirectReference* item_ref_p= writer->getPdfIndirectReference();
					 * 
					 * item_p->put( itext::PdfName::PARENT, outlines_ref_p ); item_p->put( itext::PdfName::TITLE, new
					 * itext::PdfString( JvNewStringUTF( (*it).filename.c_str() ) ) );
					 * 
					 * // wire into linked list if( prev_p ) { prev_p->put( itext::PdfName::NEXT, item_ref_p );
					 * item_p->put( itext::PdfName::PREV, prev_ref_p ); } else { // first item; wire into outlines dict
					 * outputOutlines->put( itext::PdfName::FIRST, item_ref_p ); }
					 * 
					 * // the destination itext::PdfDestination* dest_p= new
					 * itext::PdfDestination(itext::PdfDestination::FIT); itext::PdfIndirectReference* page_ref_p=
					 * writer->getPageReference( pageCount ); if( page_ref_p ) { dest_p->addPage( page_ref_p ); }
					 * item_p->put( itext::PdfName::DEST, dest_p );
					 */

					// pdf bookmarks -> children
					{
						PdfDictionary catalog = reader.getCatalog();
						PdfObject outlines = PdfReader.getPdfObject(catalog.get(PdfName.OUTLINES));
						if (outlines != null && outlines.isDictionary()) {

							PdfObject topOutline = PdfReader
									.getPdfObject(((PdfDictionary) outlines).get(PdfName.FIRST));
							if (topOutline != null && topOutline.isDictionary()) {

								ArrayList<PdfBookmark> bookmarkData = new ArrayList<PdfBookmark>();
								int rr = Bookmarks.ReadOutlines(bookmarkData, (PdfDictionary) topOutline, 0,
										reader, true);
								if (rr == 0 && !bookmarkData.isEmpty()) {

									// passed in by reference, so must use variable:
									Bookmarks.BuildBookmarksState state = new Bookmarks.BuildBookmarksState();
									state.finalChild = afterChild;
									state.finalChildRef = afterChildRef;
									state.numBookmarksTotal = numBookmarksTotal;
									Bookmarks.BuildBookmarks(writer, bookmarkData.listIterator(),
											// item_p, item_ref_p, // used for adding doc bookmarks
											outputOutlines, outputOutlinesRef, afterChild, afterChildRef,
											0, pageCount - 1, // page offset is 0-based
											0, true, state);
									afterChild = state.finalChild;
									afterChildRef = state.finalChildRef;
									numBookmarksTotal = state.numBookmarksTotal;
								}
								/*
								 * else if( rr!= 0 ) cerr << "ReadOutlines error" << endl; // debug else cerr <<
								 * "empty bookmark data" << endl; // debug
								 */
							}
						}
						/*
						 * else cerr << "no outlines" << endl; // debug
						 */
					}

					/*
					 * used for adding doc bookmarks // finished with prev; add to body if( prev_p )
					 * writer->addToBody( prev_p, prev_ref_p );
					 * 
					 * prev_p= item_p; prev_ref_p= item_ref_p;
					 */

					pageCount += readerPageCount;
				}
				/*
				 * used for adding doc bookmarks if( prev_p ) { // wire into outlines dict // finished with prev; add to
				 * body writer->addToBody( prev_p, prev_ref_p );
				 * 
				 * outputOutlines->put( itext::PdfName::LAST, prev_ref_p ); outputOutlines->put(
				 * itext::PdfName::COUNT, new itext::PdfNumber( (jint)inputPdf.size() ) ); }
				 */

				if (numBookmarksTotal != 0) { // we encountered bookmarks

					// necessary for serial appending to outlines
					if (afterChild != null && afterChildRef != null)
						writer.addToBody(afterChild, afterChildRef);

					writer.addToBody(outputOutlines, outputOutlinesRef);
					writer.getExtraCatalog().put(PdfName.OUTLINES, outputOutlinesRef);
				}
			}
		}

		return ErrorCode.NO_ERROR;
	}
}
