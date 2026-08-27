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

import java.util.Set;

class LoadableString {
	String ss = null;

	static String BufferString(String buff, int buffIndex) {
		// while( buff[buffIndex] && isspace(buff[buffIndex]) ) { ++buffIndex; }
		if (buffIndex >= buff.length())
			return "";
		if (Character.isWhitespace(buff.charAt(buffIndex))) // one or no spaces before data
			++buffIndex;
		return (buff.substring(buffIndex));
	}

	boolean LoadString(String buff, String label) {
		int labelLen = label.length();
		if (buff.startsWith(label)) {
			if (ss == null) {
				ss = BufferString(buff, labelLen);
			} else { // warning
				System.err.println("pdftk Warning: " + label + " (" + ss + ") already loaded when reading new " + label
						+ " (" + BufferString(buff, labelLen) + ") -- skipping newer item");
			}
			return true;
		}
		return false;
	}

	boolean LoadEnum(String buff, String label, Set<String> keys) {
		if (!LoadString(buff, label))
			return false;
		if (keys.contains(ss))
			return true;
		System.err.println("pdftk Warning: " + label + " invalid value " + ss);
		return false;
	}

	LoadableString(String ss) {
		this.ss = ss;
	}

	public String toString() {
		return ss;
	}
}
