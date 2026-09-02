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

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.IllegalFormatException;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfImportedPage;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;

import com.gitlab.pdftk_java.pdf.PdfCopyWithFileId;

class Burst {

	TK_Session session;
	String outputFilename;
	InputPdf inputPdf;
	boolean outputUtf8;

	Burst(TK_Session session) {
		this.session = session;
		outputFilename = session.outputFilename;
		// grab the first reader, since there's only one
		inputPdf = session.inputPdf.get(0);
		outputUtf8 = session.outputUtf8;
	}

	// burst input into pages
	ErrorCode createOutputBurst() throws DocumentException, IOException {
		ErrorCode retVal = ErrorCode.NO_ERROR;

		PdfReader inputReader = inputPdf.readers.get(0).second;
		int inputNumPages = inputPdf.numPages;

		if (outputFilename.equals("PROMPT")) {
			outputFilename = Pdftk
					.promptForFilename("Please enter a filename pattern for the PDF pages (e.g. pg_%04d.pdf):");
		}
		try {
			String s1 = String.format(outputFilename, 1);
			String s2 = String.format(outputFilename, 2);
			if (s1.equals(s2)) {
				outputFilename += "pg_%04d.pdf";
				String.format(outputFilename, 1);
			}
		} catch (IllegalFormatException e) {
			System.err.println("Error: Invalid output pattern:");
			System.err.println("   " + outputFilename);
			return ErrorCode.ERROR;
		}

		// locate the input PDF Info dictionary that holds metadata
		PdfDictionary inputInfo = null;
		{
			PdfDictionary inputTrailer = inputReader.getTrailer();
			if (inputTrailer != null) {
				PdfObject inputInfoObject = PdfReader.getPdfObject(inputTrailer.get(PdfName.INFO));
				if (inputInfoObject != null && inputInfoObject.isDictionary()) {
					// success
					inputInfo = (PdfDictionary) inputInfoObject;
				}
			}
		}

		for (int ii = 0; ii < inputNumPages; ++ii) {

			// the filename
			String pageOutputFilename = String.format(outputFilename, ii + 1);
			OutputStream outputStream = Pdftk.getOutputStreamFile(pageOutputFilename, false, false);
			if (outputStream == null) {
				retVal = ErrorCode.PARTIAL;
				continue;
			}

			Document outputDoc = new Document();
			PdfCopyWithFileId writer = new PdfCopyWithFileId(outputDoc, outputStream);

			try {
				session.prepareReaders();
				session.prepareWriter(writer);

				outputDoc.addCreator(TK_Session.CREATOR);

				outputDoc.open(); // must open writer before copying (possibly) indirect object
				// Call setFromReader() after open(),
				// otherwise topPageParent is not properly set.
				// See https://gitlab.com/pdftk-java/pdftk/issues/18
				writer.setFromReaderPublic(inputReader);

				{ // copy the Info dictionary metadata
					PdfDictionary writerInfo = writer.getInfo();
					if (writerInfo != null) {
						writerInfo.remove(PdfName.PRODUCER);
					}
					if (inputInfo != null) {
						if (writerInfo != null) {
							PdfDictionary infoCopy = writer.copyDictionaryPublic(inputInfo);
							if (infoCopy != null) {
								writerInfo.putAll(infoCopy);
							}
						}
					}
					byte[] inputReaderXmp = inputReader.getMetadata();
					if (inputReaderXmp != null) {
						writer.setXmpMetadata(inputReaderXmp);
					}
				}

				PdfImportedPage page = writer.getImportedPage(inputReader, ii + 1);
				writer.addPage(page);
			} finally {
				outputDoc.close();
				writer.close();
			}
		}

		////
		// dump document data

		String docDataFn = "doc_data.txt";
		int loc = outputFilename.lastIndexOf(File.separatorChar);
		if (loc >= 0) {
			docDataFn = outputFilename.substring(0, loc) + File.separatorChar + docDataFn;
		}
		try {
			PrintStream ofs = Pdftk.getPrintStream(docDataFn, outputUtf8);
			try {
				Report.ReportOnPdf(ofs, inputReader, outputUtf8);
			} finally {
				ofs.close();
			}
		} catch (IOException e) { // error
			System.err.println("Error: unable to open file for output: doc_data.txt");
			retVal = ErrorCode.PARTIAL;
		}
		return retVal;
	}
}
