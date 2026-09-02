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

import java.awt.geom.AffineTransform;
import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

import org.openpdf.text.DocumentException;
import org.openpdf.text.FontFactory;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.AcroFields;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.FdfReader;
import org.openpdf.text.pdf.PRIndirectReference;
import org.openpdf.text.pdf.PdfAnnotation;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfBoolean;
import org.openpdf.text.pdf.PdfContentByte;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfImportedPage;
import org.openpdf.text.pdf.PdfIndirectReference;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfRectangle;
import org.openpdf.text.pdf.PdfStamper;

import com.gitlab.pdftk_java.pdf.RichTextUtils;
import com.gitlab.pdftk_java.pdf.XfdfReaderExt;

class Filter {

	TK_Session session;
	String outputFilename;
	ArrayList<InputPdf> inputPdf;
	ArrayList<ArrayList<PageRef>> pageSeq;
	String formDataFilename;
	String backgroundFilename;
	String stampFilename;
	String updateInfoFilename;
	boolean outputNeedAppearances;
	String replacementFont;

	Filter(TK_Session session) {
		this.session = session;
		outputFilename = session.outputFilename;
		inputPdf = session.inputPdf;
		pageSeq = session.pageSeq;
		formDataFilename = session.formDataFilename;
		backgroundFilename = session.backgroundFilename;
		stampFilename = session.stampFilename;
		updateInfoFilename = session.updateInfoFilename;
		outputNeedAppearances = session.outputNeedAppearances;
		replacementFont = session.replacementFont;
	}

	////
	// when uncompressing a PDF, we add this marker to every page,
	// so the PDF is easier to navigate; when compressing a PDF,
	// we remove this marker

	static final String PAGE_MARKER = "pdftk_PageNum";

	static void addMarkToPage(PdfReader reader, int pageIndex, int pageNum) {
		PdfName pageMarker = new PdfName(PAGE_MARKER);
		PdfDictionary page = reader.getPageN(pageIndex);
		if (page != null && page.isDictionary()) {
			page.put(pageMarker, new PdfNumber(pageNum));
		}
	}

	static void addMarksToPages(PdfReader reader) {
		int numPages = reader.getNumberOfPages();
		for (int ii = 1; ii <= numPages; ++ii) { // 1-based page ref.s
			addMarkToPage(reader, ii, ii);
		}
	}

	static void removeMarkFromPage(PdfReader reader, int pageNum) {
		PdfName pageMarker = new PdfName(PAGE_MARKER);
		PdfDictionary page = reader.getPageN(pageNum);
		if (page != null && page.isDictionary()) {
			page.remove(pageMarker);
		}
	}

	static void removeMarksFromPages(PdfReader reader) {
		int numPages = reader.getNumberOfPages();
		for (int ii = 1; ii <= numPages; ++ii) { // 1-based page ref.s
			removeMarkFromPage(reader, ii);
		}
	}

	// apply operations to given PDF file
	ErrorCode createOutputFilter() throws DocumentException, IOException {
		ErrorCode retVal = ErrorCode.NO_ERROR;

		// we should have been given only a single, input file
		if (1 < inputPdf.size()) { // error
			System.err.println("Error: Only one input PDF file may be given for this");
			System.err.println("   operation.  Maybe you meant to use the \"cat\" operator?");
			return ErrorCode.ERROR;
		}

		// try opening the FDF file before we get too involved;
		// if input is stdin ("-"), don't pass it to both the FDF and XFDF readers
		FdfReader fdfReader = null;
		XfdfReaderExt xfdfReader = null;
		if (formDataFilename.equals("PROMPT")) {
			// handle case where user enters '-' or (empty) at the prompt
			formDataFilename = Pdftk.promptForFilename("Please enter a filename for the form data:");
		}
		if (!formDataFilename.isEmpty()) { // we have form data to process
			if (formDataFilename.equals("-")) { // form data on stdin

				byte[] buffer = System.in.readAllBytes();
				// first try fdf
				try {
					fdfReader = new FdfReader(new ByteArrayInputStream(buffer));
				} catch (IOException ioe) { // file open error
					// maybe it's xfdf?
					try {
						xfdfReader = new XfdfReaderExt(buffer);
					} catch (IOException | RuntimeException ioe2) { // file open error
						// A RuntimeException may occur if the input looks like an
						// XML file but does not contain an XFDF tag. Probably it
						// should be an IOException for consistency for
						// SimpleXMLDocHandler, and certainly not an unchecked
						// exception. See
						// https://gitlab.com/pdftk-java/pdftk/-/issues/125
						System.err.println("Error: Failed read form data on stdin.");
						return ErrorCode.ERROR;
					}
				}
			} else { // form data file

				// first try fdf
				try {
					fdfReader = new FdfReader(formDataFilename);
				} catch (IOException ioe) { // file open error
					// maybe it's xfdf?
					try {
						xfdfReader = new XfdfReaderExt(formDataFilename);
					} catch (IOException ioe2) { // file open error
						System.err.println("Error: Failed to open form data file: ");
						System.err.println("   " + formDataFilename);
						// ioe->printStackTrace(); // debug
						return ErrorCode.ERROR;
					}
				}
			}
		}

		// try opening the PDF background or stamp before we get too involved
		PdfReader mark = null;
		boolean background = true; // set false for stamp
		//
		// background
		if (!backgroundFilename.isEmpty()) {
			InputPdf input = new InputPdf();
			input.filename = backgroundFilename;
			input.role = "background";
			input.roleDetermined = "the background";
			InputPdf.PagesReader reader = input.addReader(false, false);
			if (reader == null)
				return ErrorCode.ERROR;
			mark = reader.second;
		}

		//
		// stamp
		if (mark == null && !stampFilename.isEmpty()) {
			background = false;
			InputPdf input = new InputPdf();
			input.filename = stampFilename;
			input.role = "stamp";
			input.roleDetermined = "the stamp";
			InputPdf.PagesReader reader = input.addReader(false, false);
			if (reader == null)
				return ErrorCode.ERROR;
			mark = reader.second;
		}

		//
		OutputStream ofs = Pdftk.getOutputStream(outputFilename, session.askAboutWarnings);
		if (ofs == null)
			return ErrorCode.ERROR; // file open error

		//
		PdfReader inputReader = inputPdf.get(0).readers.get(0).second;

		// drop the xfa?
		if (session.outputDropXfa) {
			PdfDictionary catalog = inputReader.getCatalog();
			if (catalog != null && catalog.isDictionary()) {

				PdfObject acroForm = PdfReader.getPdfObject(catalog.get(PdfName.ACROFORM));
				if (acroForm != null && acroForm.isDictionary()) {

					((PdfDictionary) acroForm).remove(PdfName.XFA);
				}
			}
		}

		// drop the xmp?
		if (session.outputDropXmp) {
			PdfDictionary catalog = inputReader.getCatalog();
			if (catalog != null) {
				catalog.remove(PdfName.METADATA);
			}
		}

		//
		PdfStamper writer = new PdfStamper(inputReader, ofs);

		try {
			DataImport.HashMapMutable moreInfo = new DataImport.HashMapMutable();

			// update the info?
			if (updateInfoFilename.equals("PROMPT")) {
				updateInfoFilename = Pdftk.promptForFilename("Please enter an Info file filename:");
			}
			if (!updateInfoFilename.isEmpty()) {
				if (updateInfoFilename.equals("-")) {
					if (!DataImport.UpdateInfo(inputReader, moreInfo, System.in, session.updateInfoUtf8)) {
						System.err.println("Warning: no Info added to output PDF.");
						retVal = ErrorCode.WARNING;
					}
				} else {
					try (FileInputStream ifs = new FileInputStream(updateInfoFilename)) {
						if (!DataImport.UpdateInfo(inputReader, moreInfo, ifs, session.updateInfoUtf8)) {
							System.err.println("Warning: no Info added to output PDF.");
							retVal = ErrorCode.WARNING;
						}
					} catch (FileNotFoundException e) { // error
						System.err.println("Error: unable to open FDF file for input: " + updateInfoFilename);
						return ErrorCode.ERROR;
					}
				}
			}

			/*
			 * // update the xmp? if( !updateXmpFilename.empty() ) { if( rdfcat_available_b ) { if(
			 * updateXmpFilename== "PROMPT" ) { promptForFilename( "Please enter an Info file filename:",
			 * updateXmpFilename ); } if( !updateXmpFilename.empty() ) { UpdateXmp( inputReader,
			 * updateXmpFilename ); } } else { // error cerr <<
			 * "Error: to use this feature, you must install the rdfcat program." << endl; cerr <<
			 * "   Perhaps the replace_xmp feature would suit you, instead?" << endl; break; } }
			 */

			// rotate pages?
			if (!pageSeq.isEmpty()) {
				for (ArrayList<PageRef> jt : pageSeq) {
					for (PageRef kt : jt) {
						TK_Session.applyRotationToPage(inputReader, kt.pageNum, kt.pageRot.value,
								kt.pageAbs);
					}
				}
			}

			if (session.outputUncompress) {
				addMarksToPages(inputReader);
			} else {
				removeMarksFromPages(inputReader);
			}
			session.prepareReaders();
			session.prepareWriter(writer);

			// fill form fields?
			if (fdfReader != null || xfdfReader != null) {
				if (inputReader.getAcroForm() != null) { // we really have a form to fill

					AcroFields fields = writer.getAcroFields();
					fields.setGenerateAppearances(true); // have iText create field appearances
					if (replacementFont != null) {
						BaseFont bf = FontFactory.getFont(replacementFont, BaseFont.IDENTITY_H, true).getBaseFont();
						if (bf == null) {
							FontFactory.registerDirectories();
							bf = FontFactory.getFont(replacementFont, BaseFont.IDENTITY_H, true).getBaseFont();
						}
						if (bf != null) {
							fields.addSubstitutionFont(bf);
						} else {
							System.err.println("Warning: could not find replacement font.");
							retVal = ErrorCode.WARNING;
						}
					}
					if ((fdfReader != null && RichTextUtils.setFieldsWithRichText(fields, fdfReader))
							|| (xfdfReader != null
									&& RichTextUtils.setFieldsWithRichText(fields, xfdfReader))) { // Rich
																										// Text
																										// input
																										// found

						// set the PDF so that Acrobat will create appearances;
						// this might appear contradictory to our setGenerateAppearances( true ) call,
						// above; setting this, here, allows us to keep the generated appearances,
						// in case the PDF is opened somewhere besides Acrobat; yet, Acrobat/Reader
						// will create the Rich Text appearance if it has a chance
						outputNeedAppearances = true;
					}
				} else { // warning
					System.err.println("Warning: input PDF is not an acroform, so its fields were not filled.");
					retVal = ErrorCode.WARNING;
				}
			}

			// flatten form fields?
			writer.setFormFlattening(session.outputFlatten);

			// cue viewer to render form field appearances?
			if (outputNeedAppearances) {
				PdfDictionary catalog = inputReader.getCatalog();
				if (catalog != null && catalog.isDictionary()) {
					PdfObject acroForm = PdfReader.getPdfObject(catalog.get(PdfName.ACROFORM));
					if (acroForm != null && acroForm.isDictionary()) {
						((PdfDictionary) acroForm).put(PdfName.NEEDAPPEARANCES, PdfBoolean.PDFTRUE);
					}
				}
			}

			// add background/watermark?
			if (mark != null) {

				int markNumPages = 1; // default: use only the first page of mark
				if (session.multiStamp || session.multiBackground) { // use all pages of mark
					markNumPages = mark.getNumberOfPages();
				}

				// the mark information; initialized inside loop
				PdfImportedPage markPage = null;
				Rectangle markPageSize = null;
				int markPageRotation = 0;
				ArrayList<PdfDictionary> markAnnots = new ArrayList<>();

				// iterate over document's pages, adding mark_page as
				// a layer above (stamp) or below (watermark) the page content;
				// scale mark_page and move it so it fits within the document's page;
				//
				int numPages = inputReader.getNumberOfPages();
				for (int ii = 0; ii < numPages;) {
					++ii; // page refs are 1-based, not 0-based

					// the mark page and its geometry
					if (ii <= markNumPages) {
						markPageSize = mark.getCropBox(ii);
						markPageRotation = mark.getPageRotation(ii);
						for (int mm = 0; mm < markPageRotation; mm += 90) {
							markPageSize = markPageSize.rotate();
						}

						// create a PdfTemplate from the first page of mark
						// (PdfImportedPage is derived from PdfTemplate)
						markPage = writer.getImportedPage(mark, ii);

						PdfDictionary markFullPage = mark.getPageN(ii);
						markAnnots = Report.getAnnots(mark, markFullPage);
					}

					// the target page geometry
					Rectangle docPageSize = inputReader.getCropBox(ii);
					int docPageRotation = inputReader.getPageRotation(ii);
					for (int mm = 0; mm < docPageRotation; mm += 90) {
						docPageSize = docPageSize.rotate();
					}

					float hScale = docPageSize.getWidth() / markPageSize.getWidth();
					float vScale = docPageSize.getHeight() / markPageSize.getHeight();
					float markScale = Math.min(hScale, vScale);

					float hTrans = (float) (docPageSize.getLeft() - markPageSize.getLeft() * markScale
							+ (docPageSize.getWidth() - markPageSize.getWidth() * markScale) / 2.0);
					float vTrans = (float) (docPageSize.getBottom() - markPageSize.getBottom() * markScale
							+ (docPageSize.getHeight() - markPageSize.getHeight() * markScale) / 2.0);

					PdfContentByte contentByte = (background) ? writer.getUnderContent(ii)
							: writer.getOverContent(ii);

					float[] trans = null;
					if (markPageRotation == 0) {
						trans = new float[] { markScale, 0, 0, markScale, hTrans, vTrans };
					} else if (markPageRotation == 90) {
						trans = new float[] { 0, -1 * markScale, markScale, 0, hTrans,
								vTrans + markPageSize.getHeight() * markScale };
					} else if (markPageRotation == 180) {
						trans = new float[] { -1 * markScale, 0, 0, -1 * markScale,
								hTrans + markPageSize.getWidth() * markScale,
								vTrans + markPageSize.getHeight() * markScale };
					} else if (markPageRotation == 270) {
						trans = new float[] { 0, markScale, -1 * markScale, 0,
								hTrans + markPageSize.getWidth() * markScale, vTrans };
					}
					if (trans != null) {
						contentByte.addTemplate(markPage, trans[0], trans[1], trans[2], trans[3], trans[4],
								trans[5]);
					}

					for (PdfDictionary annot : markAnnots) {
						PdfAnnotation newAnnot = new PdfAnnotation(writer.getWriter(), null);
						newAnnot.putAll(annot);
						for (Object key : newAnnot.getKeys()) {
							Object value = newAnnot.get((PdfName) key);
							if (value instanceof PRIndirectReference) {
								// Resolve the indirect reference from the mark reader and re-add to the writer
								PdfObject resolved = mark.getPdfObject(((PRIndirectReference) value).getNumber());
								PdfIndirectReference ind = writer.getWriter().addToBody(resolved)
										.getIndirectReference();
								newAnnot.put((PdfName) key, ind);
							}
						}
						PdfArray rect = (PdfArray) annot.get(PdfName.RECT);
						float[] rectF = new float[4];
						for (int i = 0; i < 4; ++i)
							rectF[i] = rect.getAsNumber(i).floatValue();
						AffineTransform M = new AffineTransform(trans);
						float[] newRectF = new float[4];
						M.transform(rectF, 0, newRectF, 0, 2);
						PdfRectangle newRect = new PdfRectangle(newRectF[0], newRectF[1], newRectF[2],
								newRectF[3], 0);
						newAnnot.put(PdfName.RECT, newRect);
						writer.addAnnotation(newAnnot, ii);
					}
				}
			}

			// attach file to document?
			if (!session.inputAttachFileFilename.isEmpty()) {
				Attachments attachments = new Attachments(session);
				attachments.attachFiles(inputReader, writer.getWriter());
			}

			// performed in addReader(), but this eliminates objects after e.g. drop_xfa,
			// drop_xmp
			inputReader.removeUnusedObjects();

			// done; write output
			Map<String, String> infoMap = moreInfo.dict != null ? moreInfo.dict : new HashMap<>();
			if (!infoMap.containsKey("Producer")) {
				// preserve the original Producer as-is; without this, OpenPDF appends
				// "; modified using OpenPDF x.y.z" (or sets its own default) on close
				infoMap.put("Producer", inputReader.getInfo().get("Producer"));
			}
			writer.setInfoDictionary(infoMap);
		} finally {
			writer.close();
		}
		return retVal;
	}
}
