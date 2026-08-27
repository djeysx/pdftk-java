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

class PageRef {
	int inputPdfIndex;
	int pageNum; // 1-based
	PageRotate pageRot; // DF rotation
	boolean pageAbs; // DF absolute / relative rotation

	PageRef(int inputPdfIndex, int pageNum) {
		this.inputPdfIndex = inputPdfIndex;
		this.pageNum = pageNum;
		this.pageRot = PageRotate.NORTH;
		this.pageAbs = false;
	}

	PageRef(int inputPdfIndex, int pageNum, PageRotate pageRot, boolean pageAbs) {
		this.inputPdfIndex = inputPdfIndex;
		this.pageNum = pageNum;
		this.pageRot = pageRot;
		this.pageAbs = pageAbs;
	}
}
