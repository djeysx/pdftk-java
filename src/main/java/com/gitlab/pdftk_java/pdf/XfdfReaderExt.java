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

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import org.openpdf.text.xml.simpleparser.SimpleXMLDocHandler;
import org.openpdf.text.xml.simpleparser.SimpleXMLParser;

// Replacement for the internal XfdfReader with stdin support and rich text fields.
// OpenPDF's XfdfReader lacks both features, so we reimplement it here.
public class XfdfReaderExt implements SimpleXMLDocHandler {

	private boolean foundRoot = false;
	private java.util.Stack<String> fieldNames = new java.util.Stack<>();
	private java.util.Stack<String> fieldValues = new java.util.Stack<>();

	private Map<String, String> fields = new HashMap<>();
	private Map<String, java.util.List<String>> listFields = new HashMap<>();
	private Map<String, String> fieldsRichText = new HashMap<>();
	private String fileSpec = "";

	public XfdfReaderExt(String filename) throws IOException {
		InputStream fin = null;
		try {
			// stdin support: "-" means System.in
			fin = filename.equals("-") ? System.in : new FileInputStream(filename);
			SimpleXMLParser.parse(this, fin);
		} finally {
			if (fin != null && fin != System.in) {
				try {
					fin.close();
				} catch (IOException e) {
					// ignore: reading already finished, a close failure has no consequence here
				}
			}
		}
	}

	public XfdfReaderExt(InputStream fin) throws IOException {
		try {
			SimpleXMLParser.parse(this, fin);
		} finally {
			try {
				fin.close();
			} catch (IOException e) {
				// ignore: reading already finished, a close failure has no consequence here
			}
		}
	}

	public XfdfReaderExt(byte[] xfdfIn) throws IOException {
		SimpleXMLParser.parse(this, new ByteArrayInputStream(xfdfIn));
	}

	public Map<String, String> getFields() {
		return fields;
	}

	public String getField(String name) {
		return fields.get(name);
	}

	public String getFieldValue(String name) {
		return fields.get(name);
	}

	public java.util.List<String> getListValues(String name) {
		return listFields.get(name);
	}

	public String getFieldRichValue(String name) {
		return fieldsRichText.get(name);
	}

	public String getFileSpec() {
		return fileSpec;
	}

	@Override
	public void startElement(String tag, Map<String, String> h) {
		if (!foundRoot) {
			if (!tag.equals("xfdf"))
				throw new RuntimeException("Root element is not xfdf.");
			foundRoot = true;
		}
		if (tag.equals("f")) {
			fileSpec = h.get("href");
		} else if (tag.equals("fields")) {
			fields = new HashMap<>();
			listFields = new HashMap<>();
			fieldsRichText = new HashMap<>();
		} else if (tag.equals("field")) {
			fieldNames.push(h.get("name"));
		} else if (tag.equals("value") || tag.equals("value-richtext")) {
			fieldValues.push("");
		}
	}

	@Override
	public void endElement(String tag) {
		if (tag.equals("value") || tag.equals("value-richtext")) {
			StringBuilder fName = new StringBuilder();
			for (int k = 0; k < fieldNames.size(); ++k) {
				fName.append(".").append(fieldNames.elementAt(k));
			}
			String name = fName.length() > 0 ? fName.substring(1) : "";
			String val = fieldValues.pop();
			if (tag.equals("value")) {
				String old = fields.put(name, val);
				if (old != null) {
					java.util.List<String> l = listFields.get(name);
					if (l == null) {
						l = new java.util.ArrayList<>();
						l.add(old);
					}
					l.add(val);
					listFields.put(name, l);
				}
			} else {
				fieldsRichText.put(name, val);
			}
		} else if (tag.equals("field")) {
			if (!fieldNames.isEmpty())
				fieldNames.pop();
		}
	}

	@Override
	public void startDocument() {
		fileSpec = "";
	}

	@Override
	public void endDocument() {
	}

	@Override
	public void text(String str) {
		if (fieldNames.isEmpty() || fieldValues.isEmpty())
			return;
		String val = fieldValues.pop();
		fieldValues.push(val + str);
	}
}
