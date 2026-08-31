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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

class PageRange {
	int beg, end;
	final int numPages;
	final String argv;

	PageRange(int numPages, String argv) {
		this.numPages = numPages;
		this.argv = argv;
	}

	int parseBound(String bound) {
		if (bound.equals("end"))
			return numPages;
		return Integer.parseInt(bound);
	}

	void outOfRangeError(String where) {
		System.err.println("Error: Range " + where + " page number exceeds size of PDF");
		System.err.println("   here: " + argv);
		System.err.println("   input PDF has: " + numPages + " pages.");
		System.err.println("   Exiting.");
	}

	boolean parse(StringBuilder unparsed) {
		String pageRegex = "(r?)(end|[0-9]*)";
		Pattern rangeRegex = Pattern.compile(pageRegex + "(-" + pageRegex + ")?");
		Matcher m = rangeRegex.matcher(unparsed.toString());
		m.lookingAt();
		unparsed.delete(m.start(), m.end());
		String preReverseMarker = m.group(1);
		String preRange = m.group(2);
//		String hyphen = m.group(3);
		String postReverseMarker = m.group(4);
		String postRange = m.group(5);
		return parse(preReverseMarker, preRange, postReverseMarker, postRange);
	}

	boolean parse(String preReverseMarker, String preRange, String postReverseMarker, String postRange) {

		beg = 0; // default value
		if (!preRange.isEmpty()) {
			beg = parseBound(preRange);

			if (numPages < beg) {
				// error: page number out of range
				outOfRangeError("start");
				return false;
			}

			boolean preReverse = (!preReverseMarker.isEmpty()); // single lc 'r' before page range
			if (preReverse) // above test ensures good value here
				beg = numPages - beg + 1;
		}

		end = beg; // default value
		if (postRange != null && !postRange.isEmpty()) {
			end = parseBound(postRange);

			if (numPages < end) {
				// error: page number out of range
				outOfRangeError("end");
				return false;
			}

			boolean postReverse = (!postReverseMarker.isEmpty()); // single lc 'r' before page range
			if (postReverse) // above test ensures good value here
				end = numPages - end + 1;
		}

		return true;
	}
}
