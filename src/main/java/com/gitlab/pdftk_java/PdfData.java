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

class PdfData {
	ArrayList<PdfInfo> info = new ArrayList<PdfInfo>();
	ArrayList<PdfBookmark> bookmarks = new ArrayList<PdfBookmark>();
	ArrayList<PdfPageLabel> pageLabels = new ArrayList<PdfPageLabel>();
	ArrayList<PdfPageMedia> pageMedia = new ArrayList<PdfPageMedia>();

	static final String PREFIX = "PdfID";
	static final String ID_0_LABEL = "PdfID0:";
	static final String ID_1_LABEL = "PdfID1:";
	static final String NUM_PAGES_LABEL = "NumberOfPages:";

	int numPages = -1;

	String id0 = null;
	String id1 = null;

	public String toString() {
		StringBuilder ss = new StringBuilder();
		for (PdfInfo vit : info) {
			ss.append(vit);
		}
		ss.append(ID_0_LABEL + " " + id0 + System.lineSeparator());
		ss.append(ID_1_LABEL + " " + id1 + System.lineSeparator());
		ss.append(NUM_PAGES_LABEL + " " + numPages + System.lineSeparator());
		for (PdfBookmark vit : bookmarks) {
			ss.append(vit);
		}
		return ss.toString();
	}

	boolean loadNumPages(String buff) {
		LoadableInt loader = new LoadableInt(numPages);
		boolean success = loader.LoadInt(buff, NUM_PAGES_LABEL);
		numPages = loader.ii;
		return success;
	}

	boolean loadID0(String buff) {
		LoadableString loader = new LoadableString(id0);
		boolean success = loader.LoadString(buff, ID_0_LABEL);
		id0 = loader.ss;
		return success;
	}

	boolean loadID1(String buff) {
		LoadableString loader = new LoadableString(id1);
		boolean success = loader.LoadString(buff, ID_1_LABEL);
		id1 = loader.ss;
		return success;
	}
}
