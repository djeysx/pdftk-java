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

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

enum Keyword {
	NONE,

	// the operations
	CAT, // combine pages from input PDFs into a single output
	SHUFFLE, // like cat, but interleaves pages from input ranges
	BURST, // split a single, input PDF into individual pages
	BARCODE_BURST, // barcode_burst project
	FILTER, // apply 'filters' to a single, input PDF based on output args
	DUMP_DATA, // no PDF output
	DUMP_DATA_UTF8, DUMP_DATA_FIELDS, DUMP_DATA_FIELDS_UTF8, DUMP_DATA_ANNOTS, GENERATE_FDF, UNPACK_FILES, // unpack
																														// files
																														// from
																														// input;
																														// no
																														// PDF
																														// output

	// these are treated the same as operations,
	// but they are processed using the filter operation
	FILL_FORM, // read FDF file and fill PDF form fields
	ATTACH_FILE, // attach files to output
	UPDATE_INFO, UPDATE_INFO_UTF8, // if info isn't utf-8, it is encoded using xml entities
	// UPDATE_XMP,
	BACKGROUND, // promoted from output option to operation in pdftk 1.10
	MULTIBACKGROUND, // feature added by Bernhard R. Link <brlink@debian.org>, Johann Felix Soden
	// <johfel@gmx.de>
	STAMP, MULTISTAMP, // feature added by Bernhard R. Link <brlink@debian.org>, Johann Felix Soden
	// <johfel@gmx.de>
	ROTATE, // rotate given pages as directed

	// optional attach_file arguments
	ATTACH_FILE_TO_PAGE, ATTACH_FILE_RELATION,

	// cat page range keywords
	EVEN, ODD, RANGE_MINUS,

	OUTPUT,

	// encryption & decryption
	INPUT_PW, OWNER_PW, USER_PW, USER_PERMS,

	// output arg.s, only
	ENCRYPT_40BIT, ENCRYPT_128BIT, ENCRYPT_AES128, ENCRYPT_AES256,

	// user permissions
	PERM_PRINTING, PERM_MODIFY_CONTENTS, PERM_COPY_CONTENTS, PERM_MODIFY_ANNOTATIONS, PERM_FILLIN,
	PERM_SCREEN_READERS, PERM_ASSEMBLY, PERM_DEGRADED_PRINTING, PERM_ALL,

	// filters
	FILT_UNCOMPRESS, FILT_COMPRESS,

	// forms
	FLATTEN, NEED_APPEARANCES, DROP_XFA, DROP_XMP, KEEP_FIRST_ID, KEEP_FINAL_ID, REPLACEMENT_FONT,

	// pdftk options
	VERBOSE, DONT_ASK, DO_ASK,

	// page rotation
	ROT_NORTH, ROT_EAST, ROT_SOUTH, ROT_WEST, ROT_LEFT, ROT_RIGHT, ROT_UPSIDE_DOWN;

	private static final Map<String, Keyword> BY_ENUM_NAME = buildByEnumName();

	private static Map<String, Keyword> buildByEnumName() {
		Map<String, Keyword> map = new HashMap<>();
		Arrays.stream(Keyword.values()).forEach(k -> map.put(k.name(), k));
		return map;
	}

	static Keyword isKeyword(String ss) {
		ss = ss.toLowerCase();

		Keyword k = BY_ENUM_NAME.get(ss.toUpperCase());
		if (k != null) {
			return k;
		}

		// operations
		if (ss.equals("dumpdata") || ss.equals("data_dump") || ss.equals("datadump")) {
			return Keyword.DUMP_DATA;
		} else if (ss.equals("fdfgen") || ss.equals("fdfdump") || ss.equals("dump_data_fields_fdf")) {
			return Keyword.GENERATE_FDF;
		} else if (ss.equals("fillform")) {
			return Keyword.FILL_FORM;
		} else if (ss.equals("attach_files") || ss.equals("attachfile")) {
			return Keyword.ATTACH_FILE;
		} else if (ss.equals("unpack_file") || ss.equals("unpackfiles")) {
			return Keyword.UNPACK_FILES;
		} else if (ss.equals("updateinfo")) {
			return Keyword.UPDATE_INFO;
		} else if (ss.equals("updateinfoutf8")) {
			return Keyword.UPDATE_INFO_UTF8;
		}
		/*
		 * requires more testing and work else if( strcmp( ss_copy, "update_xmp" ) || strcmp( ss_copy, "updatexmp" ) ) {
		 * return UPDATE_XMP; }
		 */

		// cat range keywords
		else if (ss.startsWith("even")) { // note: strncmp
			return Keyword.EVEN;
		} else if (ss.startsWith("odd")) { // note: strncmp
			return Keyword.ODD;
		}

		// file attachment option
		else if (ss.equals("to_page") || ss.equals("topage")) {
			return Keyword.ATTACH_FILE_TO_PAGE;
		} else if (ss.equals("relation")) {
			return Keyword.ATTACH_FILE_RELATION;
		}

		// encryption & decryption; depends on context
		else if (ss.equals("ownerpw")) {
			return Keyword.OWNER_PW;
		} else if (ss.equals("userpw")) {
			return Keyword.USER_PW;
		} else if (ss.equals("inputpw")) {
			return Keyword.INPUT_PW;
		} else if (ss.equals("allow")) {
			return Keyword.USER_PERMS;
		}

		// expect these only in output section
		else if (ss.equals("encrypt_40bits") || ss.equals("encrypt40bit") || ss.equals("encrypt40bits")
				|| ss.equals("encrypt40_bit") || ss.equals("encrypt40_bits") || ss.equals("encrypt_40_bit")
				|| ss.equals("encrypt_40_bits")) {
			return Keyword.ENCRYPT_40BIT;
		} else if (ss.equals("encrypt_128bits") || ss.equals("encrypt128bit") || ss.equals("encrypt128bits")
				|| ss.equals("encrypt128_bit") || ss.equals("encrypt128_bits") || ss.equals("encrypt_128_bit")
				|| ss.equals("encrypt_128_bits")) {
			return Keyword.ENCRYPT_128BIT;
		} else if (ss.equals("encrypt_aes_256") || ss.equals("encryptaes256") || ss.equals("encrypt256bit")
				|| ss.equals("encrypt256bits") || ss.equals("encrypt_256bit") || ss.equals("encrypt_256bits")
				|| ss.equals("encrypt_256_bit") || ss.equals("encrypt_256_bits")) {
			return Keyword.ENCRYPT_AES256;
		}

		// user permissions; must follow USER_PERMS;
		else if (ss.equals("printing")) {
			return Keyword.PERM_PRINTING;
		} else if (ss.equals("modifycontents")) {
			return Keyword.PERM_MODIFY_CONTENTS;
		} else if (ss.equals("copycontents")) {
			return Keyword.PERM_COPY_CONTENTS;
		} else if (ss.equals("modifyannotations")) {
			return Keyword.PERM_MODIFY_ANNOTATIONS;
		} else if (ss.equals("fillin")) {
			return Keyword.PERM_FILLIN;
		} else if (ss.equals("screenreaders")) {
			return Keyword.PERM_SCREEN_READERS;
		} else if (ss.equals("assembly")) {
			return Keyword.PERM_ASSEMBLY;
		} else if (ss.equals("degradedprinting")) {
			return Keyword.PERM_DEGRADED_PRINTING;
		} else if (ss.equals("allfeatures")) {
			return Keyword.PERM_ALL;
		}

		// pdftk keywords
		else if (ss.equals("uncompress")) {
			return Keyword.FILT_UNCOMPRESS;
		} else if (ss.equals("compress")) {
			return Keyword.FILT_COMPRESS;
		} else if (ss.equals("dontask")) {
			return Keyword.DONT_ASK;
		}

		// more cat range keywords
		else if (ss.equals("north")) {
			return Keyword.ROT_NORTH;
		} else if (ss.equals("south")) {
			return Keyword.ROT_SOUTH;
		} else if (ss.equals("east")) {
			return Keyword.ROT_EAST;
		} else if (ss.equals("west")) {
			return Keyword.ROT_WEST;
		} else if (ss.equals("left")) {
			return Keyword.ROT_LEFT;
		} else if (ss.equals("right")) {
			return Keyword.ROT_RIGHT;
		} else if (ss.equals("down")) {
			return Keyword.ROT_UPSIDE_DOWN;
		} else if (ss.equals("~")) {
			return Keyword.RANGE_MINUS;
		}

		return Keyword.NONE;
	}

	static Keyword consumeKeyword(StringBuilder ssb) {
		String ss = ssb.toString().toLowerCase();
		// cat range keywords
		if (ss.startsWith("even")) { // note: strncmp
			ssb.delete(0, 4);
			return Keyword.EVEN;
		} else if (ss.startsWith("odd")) { // note: strncmp
			ssb.delete(0, 3);
			return Keyword.ODD;
		} else if (ss.startsWith("~")) {
			ssb.delete(0, 1);
			return Keyword.RANGE_MINUS;
		} else {
			ssb.setLength(0);
			return isKeyword(ss);
		}
	}
}
