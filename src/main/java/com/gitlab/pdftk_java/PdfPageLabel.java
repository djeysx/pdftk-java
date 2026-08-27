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

import java.util.ArrayList;
import java.util.HashMap;

import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfPageLabels;
import org.openpdf.text.pdf.PdfString;

class PdfPageLabel {
	static final String PREFIX = "PageLabel";
	static final String BEGIN_MARK = "PageLabelBegin";
	static final String NEW_INDEX_LABEL = "PageLabelNewIndex:";
	static final String START_LABEL = "PageLabelStart:";
	static final String PREFIX_LABEL = "PageLabelPrefix:";
	static final String NUM_STYLE_LABEL = "PageLabelNumStyle:";

	enum NumberingStyle {
		DECIMAL_ARABIC_NUMERALS(PdfPageLabels.DECIMAL_ARABIC_NUMERALS, "DecimalArabicNumerals", PdfName.D),
		UPPERCASE_ROMAN_NUMERALS(PdfPageLabels.UPPERCASE_ROMAN_NUMERALS, "UppercaseRomanNumerals", PdfName.R),
		LOWERCASE_ROMAN_NUMERALS(PdfPageLabels.LOWERCASE_ROMAN_NUMERALS, "LowercaseRomanNumerals", new PdfName("r")),
		UPPERCASE_LETTERS(PdfPageLabels.UPPERCASE_LETTERS, "UppercaseLetters", PdfName.A),
		LOWERCASE_LETTERS(PdfPageLabels.LOWERCASE_LETTERS, "LowercaseLetters", new PdfName("a")),
		EMPTY(PdfPageLabels.EMPTY, "NoNumber", null), ERROR(-1, "[PDFTK ERROR]", null);

		final int value;
		final String representation;
		final PdfName tag;
		static final HashMap<String, NumberingStyle> fromString = new HashMap<String, NumberingStyle>();
		static final HashMap<PdfName, NumberingStyle> fromPdfName = new HashMap<PdfName, NumberingStyle>();

		static {
			for (NumberingStyle style : NumberingStyle.values()) {
				fromString.put(style.representation, style);
				fromPdfName.put(style.tag, style);
			}
		}

		NumberingStyle(int value, String representation, PdfName tag) {
			this.value = value;
			this.representation = representation;
			this.tag = tag;
		}
	}

	int newIndex = -1;
	int start = -1;
	String prefix = null;
	String numStyle = null;

	boolean valid() {
		return newIndex > 0 && start > 0 && numStyle != null
				&& NumberingStyle.fromString.containsKey(numStyle);
	}

	public String toString() {
		StringBuilder ss = new StringBuilder();
		ss.append(BEGIN_MARK + System.lineSeparator());
		ss.append(NEW_INDEX_LABEL + " " + newIndex + System.lineSeparator());
		ss.append(START_LABEL + " " + start + System.lineSeparator());
		if (prefix != null) {
			ss.append(PREFIX_LABEL + " " + prefix + System.lineSeparator());
		}
		ss.append(NUM_STYLE_LABEL + " " + numStyle + System.lineSeparator());
		return ss.toString();
	}

	static PdfDictionary BuildPageLabels(ArrayList<PdfPageLabel> pagelabelsData) {
		// Build a number tree manually (flat /Nums array) for the PageLabels dict.
		PdfArray nums = new PdfArray();
		for (PdfPageLabel pagelabel : pagelabelsData) {
			// key: 0-based physical page index
			nums.add(new PdfNumber(pagelabel.newIndex - 1));
			// value: label dict
			PdfDictionary labelDict = new PdfDictionary();
			NumberingStyle style = NumberingStyle.fromString.get(pagelabel.numStyle);
			if (style != null && style.tag != null) {
				labelDict.put(PdfName.S, style.tag);
			}
			if (pagelabel.prefix != null && !pagelabel.prefix.isEmpty()) {
				labelDict.put(PdfName.P, new PdfString(pagelabel.prefix));
			}
			if (pagelabel.start != 1) {
				labelDict.put(PdfName.ST, new PdfNumber(pagelabel.start));
			}
			nums.add(labelDict);
		}
		PdfDictionary result = new PdfDictionary();
		result.put(PdfName.NUMS, nums);
		return result;
	}

	boolean loadPrefix(String buff) {
		LoadableString loader = new LoadableString(prefix);
		boolean success = loader.LoadString(buff, PREFIX_LABEL);
		prefix = loader.ss;
		return success;
	}

	boolean loadNumStyle(String buff) {
		LoadableString loader = new LoadableString(numStyle);
		boolean success = loader.LoadEnum(buff, NUM_STYLE_LABEL, NumberingStyle.fromString.keySet());
		if (success)
			numStyle = loader.ss;
		return success;
	}

	boolean loadNewIndex(String buff) {
		LoadableInt loader = new LoadableInt(newIndex);
		boolean success = loader.LoadInt(buff, NEW_INDEX_LABEL);
		newIndex = loader.ii;
		return success;
	}

	boolean loadStart(String buff) {
		LoadableInt loader = new LoadableInt(start);
		boolean success = loader.LoadInt(buff, START_LABEL);
		start = loader.ii;
		return success;
	}
}
