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

import java.text.NumberFormat;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openpdf.text.Rectangle;

class LoadableRectangle {
	static final NumberFormat NUMBER_FORMAT = NumberFormat.getInstance(Locale.ROOT);

	static {
		NUMBER_FORMAT.setGroupingUsed(false);
	}

	Rectangle rr = null;

	static Rectangle BufferFloats(String buff, int buffIndex) {
		final String FLOATRE = "(-?\\d*\\.?\\d+)";
		Pattern p = Pattern.compile("\\s?" + FLOATRE + "\\s" + FLOATRE + "\\s" + FLOATRE + "\\s" + FLOATRE + ".*");
		Matcher m = p.matcher(buff.substring(buffIndex));
		if (m.matches()) {
			return new Rectangle(Float.parseFloat(m.group(1)), Float.parseFloat(m.group(2)),
					Float.parseFloat(m.group(3)), Float.parseFloat(m.group(4)));
		} else {
			return null;
		}
	}

	boolean LoadRectangle(String buff, String label) {
		int labelLen = label.length();
		if (buff.startsWith(label)) {
			if (rr == null) {
				rr = BufferFloats(buff, labelLen);
			} else { // warning
				System.err.println("pdftk Warning: " + label + " (" + position() + ") not empty when reading new "
						+ label + " (" + position(BufferFloats(buff, labelLen)) + ") -- skipping newer item");
			}
			return rr != null;
		}
		return false;
	}

	LoadableRectangle(Rectangle rr) {
		this.rr = rr;
	}

	static boolean equalPosition(Rectangle r, Rectangle s) {
		return r != null && s != null && r.getLeft() == s.getLeft() && r.getBottom() == s.getBottom()
				&& r.getRight() == s.getRight() && r.getTop() == s.getTop();
	}

	String position() {
		return position(rr);
	}

	static String position(Rectangle r) {
		if (r == null)
			return "";
		return NUMBER_FORMAT.format(r.getLeft()) + " " + NUMBER_FORMAT.format(r.getBottom()) + " " + NUMBER_FORMAT.format(r.getRight())
				+ " " + NUMBER_FORMAT.format(r.getTop());
	}

	String dimensions() {
		return dimensions(rr);
	}

	static String dimensions(Rectangle r) {
		if (r == null)
			return "";
		return NUMBER_FORMAT.format(r.getRight() - r.getLeft()) + " " + NUMBER_FORMAT.format(r.getTop() - r.getBottom());
	}
}
