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
import java.util.Map;

import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.AcroFields;
import org.openpdf.text.pdf.FdfReader;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfString;

public class RichTextUtils {

	// TEXT_UNICODE constant: use UTF-16 (includes BOM) like the original patched iText code.
	// OpenPDF uses "UnicodeBig" which lacks the BOM; pdftk needs "UTF-16" for correct behaviour.
	public static final String TEXT_UNICODE = "UTF-16";

	// Sets fields from an FdfReader and applies rich text (/RV) where present.
	// Returns true if any rich text values were found.
	public static boolean setFieldsWithRichText(AcroFields acroFields, FdfReader fdf)
			throws IOException, DocumentException {
		acroFields.setFields(fdf);
		return applyRichTextFromFdf(acroFields, fdf);
	}

	// Sets fields from an XfdfReaderExt and applies rich text where present.
	// Returns true if any rich text values were found.
	public static boolean setFieldsWithRichText(AcroFields acroFields, XfdfReaderExt xfdf)
			throws IOException, DocumentException {
		// Use standard setFields with a plain map, then apply rich text
		for (Map.Entry<String, String> entry : xfdf.getFields().entrySet()) {
			String name = entry.getKey();
			String value = entry.getValue();
			if (value != null) {
				acroFields.setField(name, value, value);
			}
		}
		return applyRichText(acroFields, xfdf);
	}

	private static boolean applyRichTextFromFdf(AcroFields acroFields, FdfReader fdf) {
		boolean found = false;
		for (String name : fdf.getAllFields().keySet()) {
			String rv = getFdfRichValue(fdf, name);
			if (rv != null) {
				applyRichTextToField(acroFields, name, rv);
				found = true;
			}
		}
		return found;
	}

	private static boolean applyRichText(AcroFields acroFields, XfdfReaderExt xfdf) {
		boolean found = false;
		for (String name : xfdf.getFields().keySet()) {
			String rv = xfdf.getFieldRichValue(name);
			if (rv != null) {
				applyRichTextToField(acroFields, name, rv);
				found = true;
			}
		}
		return found;
	}

	// Applies a rich text (/RV) value to a specific form field.
	public static void applyRichTextToField(AcroFields acroFields, String name, String richValue) {
		AcroFields.Item item = acroFields.getFieldItem(name);
		if (item == null)
			return;
		PdfDictionary merged = item.getMerged(0);
		PdfName type = merged.getAsName(PdfName.FT);
		if (!PdfName.TX.equals(type) && !PdfName.CH.equals(type))
			return;
		PdfString rv = new PdfString(richValue, TEXT_UNICODE);
		item.writeToAll(PdfName.RV, rv, AcroFields.Item.WRITE_VALUE | AcroFields.Item.WRITE_MERGED);
	}

	// Extracts the /RV (rich text) value from an FDF field dictionary.
	public static String getFdfRichValue(FdfReader fdf, String name) {
		PdfDictionary field = fdf.getField(name);
		if (field == null)
			return null;
		PdfObject rv = PdfReader.getPdfObject(field.get(PdfName.RV));
		if (rv == null)
			return null;
		if (rv.isName())
			return PdfName.decodeName(((PdfName) rv).toString());
		if (rv.isString())
			return ((PdfString) rv).toUnicodeString();
		return null;
	}
}
