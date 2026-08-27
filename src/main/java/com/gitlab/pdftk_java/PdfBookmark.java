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

class PdfBookmark {
	static final String PREFIX = "Bookmark";
	static final String BEGIN_MARK = "BookmarkBegin";
	static final String TITLE_LABEL = "BookmarkTitle:";
	static final String LEVEL_LABEL = "BookmarkLevel:";
	static final String PAGE_NUMBER_LABEL = "BookmarkPageNumber:";

	String title = null;
	int level = -1;
	int pageNum = -1; // zero means no destination

	boolean valid() {
		return (0 < level && 0 <= pageNum && title != null);
	}

	public String toString() {
		return BEGIN_MARK + System.lineSeparator() + TITLE_LABEL + " " + title + System.lineSeparator() + LEVEL_LABEL
				+ " " + level + System.lineSeparator() + PAGE_NUMBER_LABEL + " " + pageNum
				+ System.lineSeparator();
	}

	boolean loadTitle(String buff) {
		LoadableString loader = new LoadableString(title);
		boolean success = loader.LoadString(buff, TITLE_LABEL);
		title = loader.ss;
		return success;
	}

	boolean loadLevel(String buff) {
		LoadableInt loader = new LoadableInt(level);
		boolean success = loader.LoadInt(buff, LEVEL_LABEL);
		level = loader.ii;
		return success;
	}

	boolean loadPageNum(String buff) {
		LoadableInt loader = new LoadableInt(pageNum);
		boolean success = loader.LoadInt(buff, PAGE_NUMBER_LABEL);
		pageNum = loader.ii;
		return success;
	}
}
//
// ostream& operator<<( ostream& ss, const PdfBookmark& bb );
