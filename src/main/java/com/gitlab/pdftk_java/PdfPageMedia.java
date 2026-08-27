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

import org.openpdf.text.Rectangle;

class PdfPageMedia {
	static final String PREFIX = "PageMedia";
	static final String BEGIN_MARK = "PageMediaBegin";
	static final String NUMBER_LABEL = "PageMediaNumber:";
	static final String ROTATION_LABEL = "PageMediaRotation:";
	static final String RECT_LABEL = "PageMediaRect:";
	static final String DIMENSIONS_LABEL = "PageMediaDimensions:";
	static final String CROP_LABEL = "PageMediaCropRect:";

	int number = -1;
	int rotation = -1;
	Rectangle rect = null;
	Rectangle crop = null;

	boolean valid() {
		if (rotation >= 0 && rotation % 90 != 0)
			return false;
		return number > 0 && (rotation >= 0 || rect != null || crop != null);
	}

	public String toString() {
		StringBuilder ss = new StringBuilder();
		ss.append(BEGIN_MARK + System.lineSeparator());
		ss.append(NUMBER_LABEL + " " + number + System.lineSeparator());
		if (rotation != -1)
			ss.append(ROTATION_LABEL + " " + rotation + System.lineSeparator());
		if (rect != null) {
			ss.append(RECT_LABEL + " " + LoadableRectangle.position(rect) + System.lineSeparator());
			ss.append(DIMENSIONS_LABEL + " " + LoadableRectangle.dimensions(rect) + System.lineSeparator());
			if (crop != null && !LoadableRectangle.equalPosition(rect, crop)) {
				ss.append(CROP_LABEL + " " + LoadableRectangle.position(crop) + System.lineSeparator());
			}
		}
		return ss.toString();
	}

	boolean loadNumber(String buff) {
		LoadableInt loader = new LoadableInt(number);
		boolean success = loader.LoadInt(buff, NUMBER_LABEL);
		number = loader.ii;
		return success;
	}

	boolean loadRotation(String buff) {
		LoadableInt loader = new LoadableInt(rotation);
		boolean success = loader.LoadInt(buff, ROTATION_LABEL);
		rotation = (loader.ii % 360 + 360) % 360;
		return success;
	}

	boolean loadRect(String buff) {
		LoadableRectangle loader = new LoadableRectangle(rect);
		boolean success = loader.LoadRectangle(buff, RECT_LABEL);
		rect = loader.rr;
		return success;
	}

	boolean loadDimensions(String buff) {
		// Ignoring dimensions. Alternative: cross-check with Rect.
		return buff.startsWith(DIMENSIONS_LABEL);
	}

	boolean loadCrop(String buff) {
		LoadableRectangle loader = new LoadableRectangle(crop);
		boolean success = loader.LoadRectangle(buff, CROP_LABEL);
		crop = loader.rr;
		return success;
	}
}
