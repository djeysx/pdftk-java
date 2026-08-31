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
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.apache.commons.text.StringEscapeUtils;
import org.apache.commons.text.translate.CharSequenceTranslator;
import org.apache.commons.text.translate.NumericEntityEscaper;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PRStream;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfBoolean;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfString;

class Report {

	// Escape both Xml and Unicode entities
	// see
	// https://commons.apache.org/proper/commons-text/apidocs/org/apache/commons/text/StringEscapeUtils.html#ESCAPE_XML10
	private static CharSequenceTranslator XmlUnicodeEscaper = null;

	static String OutputXmlString(String jss) {
		if (XmlUnicodeEscaper == null) {
			XmlUnicodeEscaper = StringEscapeUtils.ESCAPE_XML10
					.with(NumericEntityEscaper.between(0x7f, Integer.MAX_VALUE));
		}
		return XmlUnicodeEscaper.translate(jss);
	}

	static String OutputUtf8String(String jss) {
		return jss;
	}

	static String OutputPdfString(PdfString pdfss, boolean utf8) {
		if (pdfss != null && pdfss.isString()) {
			String jss = pdfss.toUnicodeString();
			if (utf8) {
				return OutputUtf8String(jss);
			} else {
				return OutputXmlString(jss);
			}
		}
		return "";
	}

	static String OutputPdfName(PdfName pdfnn, boolean utf8) {
		if (pdfnn != null && pdfnn.isName()) {
			String jnn = pdfnn.toString();
			jnn = PdfName.decodeName(jnn);
			if (utf8) {
				return OutputUtf8String(jnn);
			} else {
				return OutputXmlString(jnn);
			}
		}
		return "";
	}

	static String OutputPdfStringOrName(PdfObject pdfoo, boolean utf8) {
		if (pdfoo != null && pdfoo.isString()) {
			return OutputPdfString((PdfString) pdfoo, utf8);
		} else if (pdfoo != null && pdfoo.isName()) {
			return OutputPdfName((PdfName) pdfoo, utf8);
		}
		return null;
	}

	static class FormField {
		String fieldType = ""; // type
		String fieldName = ""; // name
		String fieldNameAlt = ""; // alt. name
		int fieldFlags = 0; // flags
		Set<String> fieldValues = new LinkedHashSet<String>(); // value -- may be an array
		String defaultValue = ""; // default value

		// variable-text features
		int quadding = 0; // quadding (justification)
		String defaultStyle = ""; // default style (rich text)
		byte[] richTextValue = new byte[0]; // rich text value

		int maxLen = 0;

		boolean haveOptionList = false;
		// for checkboxes and such
		Set<String> states = new LinkedHashSet<String>(); // possible states
		// states as (value,display) pairs
		Set<List<String>> statesValueDisplay = new LinkedHashSet<List<String>>();
		String state = "";

		FormField() {
		}

		void copyFrom(FormField copy) {
			fieldType = copy.fieldType;
			fieldName = copy.fieldName;
			fieldNameAlt = copy.fieldNameAlt;
			fieldFlags = copy.fieldFlags;
			fieldValues = new LinkedHashSet<String>(copy.fieldValues);
			defaultValue = copy.defaultValue;
			quadding = copy.quadding;
			defaultStyle = copy.defaultStyle;
			richTextValue = Arrays.copyOf(copy.richTextValue, copy.richTextValue.length);
			maxLen = copy.maxLen;
			haveOptionList = copy.haveOptionList;
			states = new LinkedHashSet<String>(copy.states);
			statesValueDisplay = new LinkedHashSet<List<String>>();
			for (List<String> l : copy.statesValueDisplay) {
				statesValueDisplay.add(new ArrayList<String>(l));
			}
			state = copy.state;
		}

		FormField(FormField copy) {
			copyFrom(copy);
		}

		void addOptions(PdfReader reader, PdfArray opts, boolean utf8) {
			List<PdfObject> optsElements = opts.getElements();
			for (PdfObject optRef : optsElements) {
				PdfObject opt = PdfReader.getPdfObject(optRef);
				if (opt == null)
					continue;
				if (opt.isString()) {
					// Option is a text string
					states.add(OutputPdfString((PdfString) opt, utf8));
				} else if (opt.isArray()) {
					// Option is an array (value, display)
					List<PdfObject> optValueDisplayRaw = ((PdfArray) opt).getElements();
					ArrayList<String> optValueDisplay = new ArrayList<String>();
					for (PdfObject subopt : optValueDisplayRaw) {
						if (subopt.isString()) {
							optValueDisplay.add(OutputPdfString((PdfString) subopt, utf8));
						}
					}
					if (optValueDisplay.size() != 2)
						continue;
					statesValueDisplay.add(optValueDisplay);
				}
			}
		}

		void addApStates(PdfReader reader, PdfDictionary ap, PdfName stateName, boolean utf8) {
			if (ap.contains(stateName)) {
				PdfObject normalAppearance = PdfReader.getPdfObject(ap.get(stateName));
				if (normalAppearance != null && normalAppearance.isDictionary()) {
					Set<PdfName> normalAppearanceKeys = ((PdfDictionary) normalAppearance).getKeys();
					for (PdfName key : normalAppearanceKeys) {
						if (!haveOptionList || PdfName.Off.equals(key)) {
							states.add(OutputPdfName(key, utf8));
						}
					}
				}
			}
		}

		String interpretValue(String v) {
			if (fieldType.equals("Button") && haveOptionList) {
				// V is possibly not the value but an index to the Opt array
				try {
					int optionIndex = Integer.parseInt(v);
					if (optionIndex >= 0 && optionIndex < states.size()) {
						Iterator<String> it = states.iterator();
						String ret = "";
						for (int i = 0; i <= optionIndex; ++i)
							ret = it.next();
						return ret;
					}
				} catch (NumberFormatException e) {
				}
			}
			return v;
		}
	}

	static void OutputFormField(PrintStream ofs, FormField ff) {
		ofs.println("---"); // delim
		ofs.println("FieldType: " + ff.fieldType);
		ofs.println("FieldName: " + ff.fieldName);
		if (!ff.fieldNameAlt.isEmpty())
			ofs.println("FieldNameAlt: " + ff.fieldNameAlt);
		ofs.println("FieldFlags: " + ff.fieldFlags);
		for (String it : ff.fieldValues) {
			ofs.println("FieldValue: " + ff.interpretValue(it));
		}
		if (!ff.defaultValue.isEmpty())
			ofs.println("FieldValueDefault: " + ff.interpretValue(ff.defaultValue));

		ofs.print("FieldJustification: ");
		switch (ff.quadding) {
		case 0:
			ofs.println("Left");
			break;
		case 1:
			ofs.println("Center");
			break;
		case 2:
			ofs.println("Right");
			break;
		default:
			ofs.println(ff.quadding);
			break;
		}

		if (!ff.defaultStyle.isEmpty())
			ofs.println("FieldStyleDefault: " + ff.defaultStyle);
		if (ff.richTextValue.length > 0) {
			ofs.print("FieldValueRichText: ");
			try {
				ofs.write(ff.richTextValue);
			} catch (IOException e) {
			}
			ofs.println();
		}
		if (0 < ff.maxLen)
			ofs.println("FieldMaxLength: " + ff.maxLen);

		for (String it : ff.states) {
			ofs.println("FieldStateOption: " + it);
		}
		for (List<String> it : ff.statesValueDisplay) {
			ofs.println("FieldStateOption: " + it.get(0));
			ofs.println("FieldStateOptionDisplay: " + it.get(1));
		}
	}

	static boolean ReportAcroFormFields(PrintStream ofs, PdfArray kidsArray, FormField accState, PdfReader reader,
			boolean utf8) {
		FormField prevState = new FormField(accState);
		boolean retVal = false;

		List<PdfObject> kids = kidsArray.getElements();
		if (kids != null) {
			for (PdfObject kidRef : kids) {

				PdfObject kidObject = PdfReader.getPdfObject(kidRef);
				if (kidObject != null && kidObject.isDictionary()) {
					PdfDictionary kid = (PdfDictionary) kidObject;

					// field type
					if (kid.contains(PdfName.FT)) {
						PdfObject ft = PdfReader.getPdfObject(kid.get(PdfName.FT));
						if (ft != null && ft.isName()) {

							if (ft.equals(PdfName.BTN)) { // button
								accState.fieldType = "Button";
							} else if (ft.equals(PdfName.TX)) { // text
								accState.fieldType = "Text";
							} else if (ft.equals(PdfName.CH)) { // choice
								accState.fieldType = "Choice";
							} else if (ft.equals(PdfName.SIG)) { // signature
								accState.fieldType = "Signature";
							} else { // warning
								System.err.println("pdftk Warning in ReportAcroFormFields(): unexpected field type;");
							}
						}
					}

					// field name; special inheritance rule: prepend parent name
					if (kid.contains(PdfName.T)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.T));
						if (pdfs != null && pdfs.isString()) {
							if (!accState.fieldName.isEmpty()) {
								accState.fieldName = accState.fieldName + ".";
							}
							accState.fieldName = accState.fieldName + OutputPdfString((PdfString) pdfs, utf8);
						}
					}

					// field alt. name
					if (kid.contains(PdfName.TU)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.TU));
						if (pdfs != null && pdfs.isString()) {
							accState.fieldNameAlt = OutputPdfString((PdfString) pdfs, utf8);
						}
					} else {
						accState.fieldNameAlt = "";
					}

					// field flags; inheritable
					if (kid.contains(PdfName.FF)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.FF));
						if (pdfs != null && pdfs.isNumber()) {
							accState.fieldFlags = ((PdfNumber) pdfs).intValue();
						}
					}

					// field value; inheritable; may be string or name
					if (kid.contains(PdfName.V)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.V));
						if (pdfs == null)
							continue;

						String maybeOutput = OutputPdfStringOrName(pdfs, utf8);

						if (maybeOutput != null) {
							accState.fieldValues.add(maybeOutput);
						} else if (pdfs.isArray()) {
							// multiple selections
							List<PdfObject> selectedValues = ((PdfArray) pdfs).getElements();
							for (PdfObject selectedValueRef : selectedValues) {
								PdfObject resolvedElement = PdfReader.getPdfObject(selectedValueRef);
								String maybeOutput2 = OutputPdfStringOrName(resolvedElement, utf8);
								if (maybeOutput2 != null) {
									accState.fieldValues.add(maybeOutput2);
								}
							}
						}
					}

					// default value; inheritable
					if (kid.contains(PdfName.DV)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.DV));
						String maybeOutput = OutputPdfStringOrName(pdfs, utf8);
						if (maybeOutput != null) {
							accState.defaultValue = maybeOutput;
						}
					}

					// quadding; inheritable
					if (kid.contains(PdfName.Q)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.Q));
						if (pdfs != null && pdfs.isNumber()) {
							accState.quadding = ((PdfNumber) pdfs).intValue();
						}
					}

					// default style
					if (kid.contains(PdfName.DS)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.DS));
						if (pdfs != null && pdfs.isString()) {
							accState.defaultStyle = OutputPdfString((PdfString) pdfs, utf8);
						}
					} else {
						accState.defaultStyle = "";
					}

					// rich text value; may be a string or a stream
					if (kid.contains(PdfName.RV)) {
						PdfObject pdfo = PdfReader.getPdfObject(kid.get(PdfName.RV));
						if (pdfo != null && pdfo.isString()) { // string
							String nameOss = OutputPdfString((PdfString) pdfo, utf8);
							accState.richTextValue = nameOss.getBytes(StandardCharsets.UTF_8);
						} else if (pdfo != null && pdfo.isStream()) { // stream
							accState.richTextValue = ((PRStream) pdfo).getBytes();
						}
					} else {
						accState.richTextValue = new byte[0];
					}

					// maximum length; inheritable
					if (kid.contains(PdfName.MAXLEN)) {
						PdfObject pdfs = PdfReader.getPdfObject(kid.get(PdfName.MAXLEN));
						if (pdfs != null && pdfs.isNumber()) {
							accState.maxLen = ((PdfNumber) pdfs).intValue();
						}
					}

					// list-box / combo-box possible states
					if (kid.contains(PdfName.OPT)) {
						PdfObject kidOpts = PdfReader.getPdfObject(kid.get(PdfName.OPT));
						if (kidOpts != null && kidOpts.isArray()) {
							accState.haveOptionList = true;
							accState.addOptions(reader, (PdfArray) kidOpts, utf8);
						}
					}

					// available states
					if (kid.contains(PdfName.AP)) {
						PdfObject apObject = PdfReader.getPdfObject(kid.get(PdfName.AP));
						if (apObject != null && apObject.isDictionary()) {
							PdfDictionary ap = (PdfDictionary) apObject;

							// this is one way to cull button option names: iterate over
							// appearance state names
							accState.addApStates(reader, ap, PdfName.N, utf8);
							accState.addApStates(reader, ap, PdfName.D, utf8);
							accState.addApStates(reader, ap, PdfName.R, utf8);
						}
					}

					if (kid.contains(PdfName.KIDS)) { // recurse
						PdfObject kidKids = PdfReader.getPdfObject(kid.get(PdfName.KIDS));
						if (kidKids != null && kidKids.isArray()) {

							boolean kidsHaveNames = ReportAcroFormFields(ofs, (PdfArray) kidKids, accState,
									reader, utf8);

							if (!kidsHaveNames && kid.contains(PdfName.T)) {
								// dump form field
								OutputFormField(ofs, accState);
							}

							// reset state;
							accState.copyFrom(prevState);

							// record field names found in subtree
							retVal |= kidsHaveNames;
						} else { // error
						}
					} else if (kid.contains(PdfName.T)) {
						// term. field; dump form field
						OutputFormField(ofs, accState);

						// reset state;
						accState.copyFrom(prevState);

						// record presense of field name
						retVal = true;
					}
				}
			}
		} else { // warning
			System.err.println("pdftk Warning in ReportAcroFormFields(): unable to get ArrayList;");
		}

		return retVal;
	}

	static void ReportAcroFormFields(PrintStream ofs, PdfReader reader, boolean utf8) {
		PdfDictionary catalog = reader.getCatalog();
		if (catalog != null && catalog.isDictionary()) {

			PdfObject acroForm = PdfReader.getPdfObject(catalog.get(PdfName.ACROFORM));
			if (acroForm != null && acroForm.isDictionary()) {

				PdfObject fields = PdfReader.getPdfObject(((PdfDictionary) acroForm).get(PdfName.FIELDS));
				if (fields != null && fields.isArray()) {

					// enter recursion
					FormField rootFieldState = new FormField();
					ReportAcroFormFields(ofs, (PdfArray) fields, rootFieldState, reader, utf8);
				}
			}
		} else { // error
			System.err.println("pdftk Error in ReportAcroFormFields(): unable to access PDF catalog;");
		}
	}

	static void ReportAction(PrintStream ofs, PdfReader reader, PdfDictionary action, boolean utf8,
			String prefix) {
		if (action.contains(PdfName.S)) {
			PdfObject actionSubtype = PdfReader.getPdfObject(action.get(PdfName.S));

			// URI action
			if (actionSubtype.equals(PdfName.URI)) {
				ofs.println(prefix + "ActionSubtype: URI");

				// report URI
				if (action.contains(PdfName.URI)) {
					PdfObject uri = PdfReader.getPdfObject(action.get(PdfName.URI));
					if (uri != null && uri.isString()) {

						ofs.println(prefix + "ActionURI: " + OutputPdfString((PdfString) uri, utf8));
					}
				}

				// report IsMap
				if (action.contains(PdfName.ISMAP)) {
					PdfObject ismap = PdfReader.getPdfObject(action.get(PdfName.ISMAP));
					if (ismap != null && ismap.isBoolean() && ((PdfBoolean) ismap).booleanValue()) {
						ofs.println(prefix + "ActionIsMap: true");
					} else {
						ofs.println(prefix + "ActionIsMap: false");
					}
				}
			}
		}

		// subsequent actions? can be a single action or an array
		if (action.contains(PdfName.NEXT)) {
			PdfObject next = PdfReader.getPdfObject(action.get(PdfName.NEXT));
			if (next != null && next.isDictionary()) {
				ReportAction(ofs, reader, (PdfDictionary) next, utf8, prefix);
			} else if (next != null && next.isArray()) {
				List<PdfObject> actions = ((PdfArray) next).getElements();
				for (PdfObject ii : actions) {
					PdfObject nextAction = PdfReader.getPdfObject(ii);
					if (nextAction != null && nextAction.isDictionary())
						ReportAction(ofs, reader, (PdfDictionary) nextAction, utf8, prefix); // recurse
				}
			}
		}
	}

	static final int LLx = 0;
	static final int LLy = 1;
	static final int URx = 2;
	static final int URy = 3;

	static void ReportAnnot(PrintStream ofs, PdfReader reader, int pageNum, PdfDictionary page,
			PdfDictionary annot, boolean utf8) {
		// report things common to all annots

		// subtype
		PdfObject subtype = PdfReader.getPdfObject(annot.get(PdfName.SUBTYPE));
		if (subtype != null && subtype.isName()) {
			ofs.println("AnnotSubtype: " + OutputPdfName((PdfName) subtype, utf8));
		}

		////
		// rect

		// get raw rect from annot
		float[] rect = { 0.0f, 0.0f, 0.0f, 0.0f };
		PdfObject rectObject = PdfReader.getPdfObject(annot.get(PdfName.RECT));
		if (rectObject != null && rectObject.isArray()) {
			List<PdfObject> rectElements = ((PdfArray) rectObject).getElements();
			if (rectElements.size() == 4) {

				for (int ii = 0; ii < 4; ++ii) {
					PdfObject coord = PdfReader.getPdfObject(rectElements.get(ii));
					if (coord != null && coord.isNumber()) {
						rect[ii] = (float) ((PdfNumber) coord).floatValue();
					} else {
						rect[ii] = -1; // error value
					}
				}
			}
		}

		// transform rect according to page crop box
		// grab width and height for later xform
		float pageCropWidth = 0;
		float pageCropHeight = 0;
		{
			Rectangle pageCrop = reader.getCropBox(pageNum);
			rect[0] = rect[0] - pageCrop.getLeft();
			rect[1] = rect[1] - pageCrop.getBottom();
			rect[2] = rect[2] - pageCrop.getLeft();
			rect[3] = rect[3] - pageCrop.getBottom();

			pageCropWidth = (float) (pageCrop.getRight() - pageCrop.getLeft());
			pageCropHeight = (float) (pageCrop.getTop() - pageCrop.getBottom());
		}

		// create new rect based on page rotation
		int pageRot = (int) (reader.getPageRotation(pageNum)) % 360;
		float[] rotRect = { 0.0f, 0.0f, 0.0f, 0.0f };
		switch (pageRot) {
		case 90:
			rotRect[0] = rect[LLy];
			rotRect[1] = pageCropWidth - rect[URx];
			rotRect[2] = rect[URy];
			rotRect[3] = pageCropWidth - rect[LLx];
			break;

		case 180:
			rotRect[0] = pageCropWidth - rect[URx];
			rotRect[1] = pageCropHeight - rect[URy];
			rotRect[2] = pageCropWidth - rect[LLx];
			rotRect[3] = pageCropHeight - rect[LLy];
			break;

		case 270:
			rotRect[0] = pageCropHeight - rect[URy];
			rotRect[1] = rect[LLx];
			rotRect[2] = pageCropHeight - rect[LLy];
			rotRect[3] = rect[URx];
			break;

		default: // 0 deg
			rotRect[0] = rect[0];
			rotRect[1] = rect[1];
			rotRect[2] = rect[2];
			rotRect[3] = rect[3];
			break;
		}

		// output rotated rect
		ofs.println("AnnotRect: " + rotRect[0] + " " + rotRect[1] + " " + rotRect[2] + " " + rotRect[3]);
	}

	static ArrayList<PdfDictionary> getAnnots(PdfReader reader, PdfDictionary page) {
		ArrayList<PdfDictionary> ret = new ArrayList<PdfDictionary>();
		PdfObject annots = PdfReader.getPdfObject(page.get(PdfName.ANNOTS));
		if (annots == null || !annots.isArray())
			return ret;

		List<PdfObject> annotsElements = ((PdfArray) annots).getElements();

		for (PdfObject jj : annotsElements) {

			PdfObject annotObject = PdfReader.getPdfObject(jj);
			if (annotObject == null || !annotObject.isDictionary())
				continue;

			PdfDictionary annot = (PdfDictionary) annotObject;
			PdfObject type = PdfReader.getPdfObject(annot.get(PdfName.TYPE));
			if (!PdfName.ANNOT.equals(type))
				continue;

			ret.add(annot);
		}

		return ret;
	}

	static void ReportAnnots(PrintStream ofs, PdfReader reader, boolean utf8) {
		reader.resetReleasePage();

		////
		// document information

		// document page count
		ofs.println("NumberOfPages: " + (int) reader.getNumberOfPages());

		// document base url
		PdfObject uri = PdfReader.getPdfObject(reader.getCatalog().get(PdfName.URI));
		if (uri != null && uri.isDictionary()) {

			PdfObject base = PdfReader.getPdfObject(((PdfDictionary) uri).get(new PdfName("Base")));
			if (base != null && base.isString()) {
				ofs.println("PdfUriBase: " + OutputPdfString((PdfString) base, utf8));
			}
		}

		////
		// iterate over pages

		for (int ii = 1; ii <= reader.getNumberOfPages(); ++ii) {
			PdfDictionary page = reader.getPageN(ii);
			List<PdfDictionary> annots = getAnnots(reader, page);

			// iterate over annotations
			for (PdfDictionary annot : annots) {
				PdfObject subtype = PdfReader.getPdfObject(annot.get(PdfName.SUBTYPE));

				ofs.println("---"); // delim
				ReportAnnot(ofs, reader, ii, page, annot, utf8); // base annot items
				ofs.println("AnnotPageNumber: " + ii);

				// link annotation
				if (subtype.equals(PdfName.LINK)) {
					// link-specific items
					if (annot.contains(PdfName.A)) { // action
						PdfObject action = PdfReader.getPdfObject(annot.get(PdfName.A));
						if (action != null && action.isDictionary()) {

							ReportAction(ofs, reader, (PdfDictionary) action, utf8, "Annot");
						}
					}
				}
			}
			reader.releasePage(ii);
		}
		reader.resetReleasePage();
	}

	static void ReportOutlines(PrintStream ofs, PdfDictionary outline, PdfReader reader, boolean utf8) {
		ArrayList<PdfBookmark> bookmarkData = new ArrayList<PdfBookmark>();
		Bookmarks.ReadOutlines(bookmarkData, outline, 0, reader, utf8);

		for (PdfBookmark it : bookmarkData) {
			ofs.print(it);
		}
	}

	static void ReportInfo(PrintStream ofs, PdfReader reader, PdfDictionary info, boolean utf8) {
		if (info != null && info.isDictionary()) {
			Set<PdfName> keys = info.getKeys();

			// iterate over Info keys
			for (PdfName key : keys) {

				int keyLen = key.getBytes().length - 1; // minus one for init. slash

				PdfObject value = PdfReader.getPdfObject(info.get(key));

				// don't output empty keys or values
				if (0 < keyLen && value.isString() && 0 < ((PdfString) value).toUnicodeString().length()) { // ouput
					ofs.println(PdfInfo.BEGIN_MARK);

					ofs.println(PdfInfo.KEY_LABEL + " " + OutputPdfName(key, utf8));

					ofs.println(PdfInfo.VALUE_LABEL + " " + OutputPdfString((PdfString) value, utf8));
				}
			}

		} else { // error
		}
	}

	static class DanglingObject {
		PdfObject o;
	}

	static void ReportPageLabels(PrintStream ofs, PdfDictionary numtreeNode, PdfReader reader, boolean utf8,
			DanglingObject dangling)
	// if *numtreeNode has Nums, report them;
	// else if *numtreeNode has Kids, recurse
	// output 1-based page numbers; that's what we do for bookmarks
	{
		PdfObject nums = PdfReader.getPdfObject(numtreeNode.get(PdfName.NUMS));
		if (nums != null && nums.isArray()) {
			// report page numbers

			// This array should be even, but seen odd in the wild.
			// https://gitlab.com/pdftk-java/pdftk/-/issues/144
			// If the array is odd-length, we add the last element to the
			// beginning of the next array.
			List<PdfObject> labels = ((PdfArray) nums).getElements();
			if (dangling != null && dangling.o != null) {
				labels.add(0, dangling.o);
				dangling.o = null;
			}
			for (Iterator<PdfObject> labelsIterator = labels.iterator(); labelsIterator.hasNext();) {

				// label index
				PdfObject index = PdfReader.getPdfObject(labelsIterator.next());
				if (!labelsIterator.hasNext()) {
					dangling.o = index;
					return;
				}

				// label dictionary
				PdfObject labelObject = PdfReader.getPdfObject(labelsIterator.next());

				if (index != null && index.isNumber() && labelObject != null && labelObject.isDictionary()) {
					PdfDictionary label = (PdfDictionary) labelObject;
					PdfPageLabel pagelabel = new PdfPageLabel();

					// PageLabelNewIndex
					pagelabel.newIndex = ((PdfNumber) index).intValue() + 1;

					{ // PageLabelStart
						PdfObject start = PdfReader.getPdfObject(label.get(PdfName.ST));
						if (start != null && start.isNumber()) {
							pagelabel.start = ((PdfNumber) start).intValue();
						} else {
							pagelabel.start = 1; // the default
						}
					}

					{ // PageLabelPrefix
						PdfObject prefix = PdfReader.getPdfObject(label.get(PdfName.P));
						if (prefix != null && prefix.isString()) {
							pagelabel.prefix = OutputPdfString((PdfString) prefix, utf8);
						}
					}

					{ // PageLabelNumStyle
						PdfObject style = PdfReader.getPdfObject(label.get(PdfName.S));
						if (style != null && style.isName()) {
							pagelabel.numStyle = PdfPageLabel.NumberingStyle.fromPdfName.getOrDefault(style,
									PdfPageLabel.NumberingStyle.ERROR).representation;
						} else { // default
							pagelabel.numStyle = PdfPageLabel.NumberingStyle.EMPTY.representation;
						}
					}

					ofs.print(pagelabel);

				} else { // error
					ofs.println("[PDFTK ERROR: INVALID label IN ReportPageLabelNode]");
				}
			}
		} else { // try recursing
			PdfObject kids = PdfReader.getPdfObject(numtreeNode.get(PdfName.KIDS));
			if (kids != null && kids.isArray()) {

				dangling = new DanglingObject();
				List<PdfObject> kidsElements = ((PdfArray) kids).getElements();
				for (PdfObject kidRef : kidsElements) {

					PdfObject kid = PdfReader.getPdfObject(kidRef);
					if (kid != null && kid.isDictionary()) {
						// recurse
						ReportPageLabels(ofs, (PdfDictionary) kid, reader, utf8, dangling);
					} else { // error
						ofs.println("[PDFTK ERROR: INVALID kid]");
					}
				}
			} else { // error; a number tree must have one or the other
				ofs.println("[PDFTK ERROR: INVALID PAGE LABEL NUMBER TREE]");
			}
		}
	}

	static void ReportPageMedia(PrintStream ofs, int numPages, PdfReader reader, boolean utf8) {
		// page metrics, rotation, stamptkData
		for (int ii = 1; ii <= numPages; ++ii) {
			PdfDictionary page = reader.getPageN(ii);

			PdfPageMedia pagemedia = new PdfPageMedia();
			pagemedia.number = ii;
			pagemedia.rotation = reader.getPageRotation(ii);
			pagemedia.rect = reader.getPageSize(ii);
			pagemedia.crop = reader.getBoxSize(ii, "crop");

			ofs.print(pagemedia);

			PdfString stamptkData_p = page.getAsString(new PdfName("STAMPTKDATA"));
			if (stamptkData_p != null) {
				ofs.println("PageMediaStamptkData: " + OutputPdfString(stamptkData_p, utf8));
			}

			reader.releasePage(ii);
		}
	}

	static void ReportOnPdf(PrintStream ofs, PdfReader reader, boolean utf8) {
		{ // trailer data
			PdfDictionary trailer = reader.getTrailer();
			if (trailer != null) {

				{ // metadata
					PdfObject info = PdfReader.getPdfObject(trailer.get(PdfName.INFO));
					if (info != null && info.isDictionary()) {

						ReportInfo(ofs, reader, (PdfDictionary) info, utf8);
					} else { // warning
						System.err.println("Warning: no info dictionary found");
					}
				}

				{ // pdf ID; optional
					PdfObject id = PdfReader.getPdfObject(trailer.get(PdfName.ID));
					if (id != null && id.isArray()) {

						List<PdfObject> idElements = ((PdfArray) id).getElements();

						for (int ii = 0; ii < idElements.size(); ++ii) {
							ofs.print("PdfID" + ii + ": ");

							PdfObject idSs = PdfReader.getPdfObject(idElements.get(ii));
							if (idSs != null && idSs.isString()) {

								byte[] bb = ((PdfString) idSs).getBytes();
								if (bb != null && bb.length > 0) {
									ofs.print(HexFormat.of().formatHex(bb));
								}
							} else { // error
								System.err.println("pdftk Error in ReportOnPdf(): invalid pdf id array string;");
							}

							ofs.println();
						}
					}
				}

			} else { // error
				System.err.println("pdftk Error in ReportOnPdf(): invalid trailer;");
			}
		}

		int numPages = reader.getNumberOfPages();

		{ // number of pages and outlines
			PdfObject catalog = reader.getCatalog();
			if (catalog != null && catalog.isDictionary()) {

				// number of pages
				/*
				 * itext::PdfDictionary* pages_p= (itext::PdfDictionary*) reader->getPdfObject( catalog->get(
				 * itext::PdfName::PAGES ) ); if( pages_p && pages_p->isDictionary() ) {
				 * 
				 * itext::PdfNumber* count_p= (itext::PdfNumber*) reader->getPdfObject( pages_p->get(
				 * itext::PdfName::COUNT ) ); if( count_p && count_p->isNumber() ) {
				 * 
				 * ofs << "NumberOfPages: " << (unsigned int)count_p->intValue() << endl; } else { // error cerr <<
				 * "pdftk Error in ReportOnPdf(): invalid count_p;" << endl; } } else { // error cerr <<
				 * "pdftk Error in ReportOnPdf(): invalid pages_p;" << endl; }
				 */
				ofs.println("NumberOfPages: " + numPages);

				// outlines; optional
				PdfObject outlines = PdfReader.getPdfObject(((PdfDictionary) catalog).get(PdfName.OUTLINES));
				if (outlines != null && outlines.isDictionary()) {

					PdfObject topOutline = PdfReader.getPdfObject(((PdfDictionary) outlines).get(PdfName.FIRST));
					if (topOutline != null && topOutline.isDictionary()) {

						ReportOutlines(ofs, (PdfDictionary) topOutline, reader, utf8);
					} else { // error
						// okay, not a big deal
						// cerr << "Internal Error: invalid topOutline in ReportOnPdf()" << endl;
					}
				}

			} else { // error
				System.err.println("pdftk Error in ReportOnPdf(): couldn't find catalog;");
			}
		}

		ReportPageMedia(ofs, numPages, reader, utf8);

		{ // page labels (a/k/a logical page numbers)
			PdfDictionary catalog = reader.getCatalog();
			if (catalog != null) {

				PdfObject pagelabels = PdfReader.getPdfObject(catalog.get(PdfName.PAGELABELS));
				if (pagelabels != null && pagelabels.isDictionary()) {

					ReportPageLabels(ofs, (PdfDictionary) pagelabels, reader, utf8, null);
				}
			} else { // error
				System.err.println("pdftk Error in ReportOnPdf(): couldn't find catalog (2);");
			}
		}
	} // end: ReportOnPdf
}
