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
	none_k,

	// the operations
	cat_k, // combine pages from input PDFs into a single output
	shuffle_k, // like cat, but interleaves pages from input ranges
	burst_k, // split a single, input PDF into individual pages
	barcode_burst_k, // barcode_burst project
	filter_k, // apply 'filters' to a single, input PDF based on output args
	dump_data_k, // no PDF output
	dump_data_utf8_k, dump_data_fields_k, dump_data_fields_utf8_k, dump_data_annots_k, generate_fdf_k, unpack_files_k, // unpack
																														// files
																														// from
																														// input;
																														// no
																														// PDF
																														// output

	// these are treated the same as operations,
	// but they are processed using the filter operation
	fill_form_k, // read FDF file and fill PDF form fields
	attach_file_k, // attach files to output
	update_info_k, update_info_utf8_k, // if info isn't utf-8, it is encoded using xml entities
	// update_xmp_k,
	background_k, // promoted from output option to operation in pdftk 1.10
	multibackground_k, // feature added by Bernhard R. Link <brlink@debian.org>, Johann Felix Soden
	// <johfel@gmx.de>
	stamp_k, multistamp_k, // feature added by Bernhard R. Link <brlink@debian.org>, Johann Felix Soden
	// <johfel@gmx.de>
	rotate_k, // rotate given pages as directed

	// optional attach_file arguments
	attach_file_to_page_k, attach_file_relation_k,

	// cat page range keywords
	even_k, odd_k, range_minus_k,

	output_k,

	// encryption & decryption
	input_pw_k, owner_pw_k, user_pw_k, user_perms_k,

	// output arg.s, only
	encrypt_40bit_k, encrypt_128bit_k, encrypt_aes128_k,

	// user permissions
	perm_printing_k, perm_modify_contents_k, perm_copy_contents_k, perm_modify_annotations_k, perm_fillin_k,
	perm_screen_readers_k, perm_assembly_k, perm_degraded_printing_k, perm_all_k,

	// filters
	filt_uncompress_k, filt_compress_k,

	// forms
	flatten_k, need_appearances_k, drop_xfa_k, drop_xmp_k, keep_first_id_k, keep_final_id_k, replacement_font_k,

	// pdftk options
	verbose_k, dont_ask_k, do_ask_k,

	// page rotation
	rot_north_k, rot_east_k, rot_south_k, rot_west_k, rot_left_k, rot_right_k, rot_upside_down_k;

	private static final Map<String, Keyword> BY_ENUM_NAME = buildByEnumName();

	private static Map<String, Keyword> buildByEnumName() {
		Map<String, Keyword> map = new HashMap<>();
		Arrays.stream(Keyword.values()).forEach(k -> map.put(k.name(), k));
		return map;
	}

	static Keyword is_keyword(String ss) {
		ss = ss.toLowerCase();

		Keyword k = BY_ENUM_NAME.get(ss + "_k");
		if (k != null) {
			return k;
		}

		// operations
		if (ss.equals("dumpdata") || ss.equals("data_dump") || ss.equals("datadump")) {
			return Keyword.dump_data_k;
		} else if (ss.equals("fdfgen") || ss.equals("fdfdump") || ss.equals("dump_data_fields_fdf")) {
			return Keyword.generate_fdf_k;
		} else if (ss.equals("fillform")) {
			return Keyword.fill_form_k;
		} else if (ss.equals("attach_files") || ss.equals("attachfile")) {
			return Keyword.attach_file_k;
		} else if (ss.equals("unpack_file") || ss.equals("unpackfiles")) {
			return Keyword.unpack_files_k;
		} else if (ss.equals("updateinfo")) {
			return Keyword.update_info_k;
		} else if (ss.equals("updateinfoutf8")) {
			return Keyword.update_info_utf8_k;
		}
		/*
		 * requires more testing and work else if( strcmp( ss_copy, "update_xmp" ) || strcmp( ss_copy, "updatexmp" ) ) {
		 * return update_xmp_k; }
		 */

		// cat range keywords
		else if (ss.startsWith("even")) { // note: strncmp
			return Keyword.even_k;
		} else if (ss.startsWith("odd")) { // note: strncmp
			return Keyword.odd_k;
		}

		// file attachment option
		else if (ss.equals("to_page") || ss.equals("topage")) {
			return Keyword.attach_file_to_page_k;
		} else if (ss.equals("relation")) {
			return Keyword.attach_file_relation_k;
		}

		// encryption & decryption; depends on context
		else if (ss.equals("ownerpw")) {
			return Keyword.owner_pw_k;
		} else if (ss.equals("userpw")) {
			return Keyword.user_pw_k;
		} else if (ss.equals("inputpw")) {
			return Keyword.input_pw_k;
		} else if (ss.equals("allow")) {
			return Keyword.user_perms_k;
		}

		// expect these only in output section
		else if (ss.equals("encrypt_40bits") || ss.equals("encrypt40bit") || ss.equals("encrypt40bits")
				|| ss.equals("encrypt40_bit") || ss.equals("encrypt40_bits") || ss.equals("encrypt_40_bit")
				|| ss.equals("encrypt_40_bits")) {
			return Keyword.encrypt_40bit_k;
		} else if (ss.equals("encrypt_128bits") || ss.equals("encrypt128bit") || ss.equals("encrypt128bits")
				|| ss.equals("encrypt128_bit") || ss.equals("encrypt128_bits") || ss.equals("encrypt_128_bit")
				|| ss.equals("encrypt_128_bits")) {
			return Keyword.encrypt_128bit_k;
		}

		// user permissions; must follow user_perms_k;
		else if (ss.equals("printing")) {
			return Keyword.perm_printing_k;
		} else if (ss.equals("modifycontents")) {
			return Keyword.perm_modify_contents_k;
		} else if (ss.equals("copycontents")) {
			return Keyword.perm_copy_contents_k;
		} else if (ss.equals("modifyannotations")) {
			return Keyword.perm_modify_annotations_k;
		} else if (ss.equals("fillin")) {
			return Keyword.perm_fillin_k;
		} else if (ss.equals("screenreaders")) {
			return Keyword.perm_screen_readers_k;
		} else if (ss.equals("assembly")) {
			return Keyword.perm_assembly_k;
		} else if (ss.equals("degradedprinting")) {
			return Keyword.perm_degraded_printing_k;
		} else if (ss.equals("allfeatures")) {
			return Keyword.perm_all_k;
		}

		// pdftk keywords
		else if (ss.equals("uncompress")) {
			return Keyword.filt_uncompress_k;
		} else if (ss.equals("compress")) {
			return Keyword.filt_compress_k;
		} else if (ss.equals("dontask")) {
			return Keyword.dont_ask_k;
		}

		// more cat range keywords
		else if (ss.equals("north")) {
			return Keyword.rot_north_k;
		} else if (ss.equals("south")) {
			return Keyword.rot_south_k;
		} else if (ss.equals("east")) {
			return Keyword.rot_east_k;
		} else if (ss.equals("west")) {
			return Keyword.rot_west_k;
		} else if (ss.equals("left")) {
			return Keyword.rot_left_k;
		} else if (ss.equals("right")) {
			return Keyword.rot_right_k;
		} else if (ss.equals("down")) {
			return Keyword.rot_upside_down_k;
		} else if (ss.equals("~")) {
			return Keyword.range_minus_k;
		}

		return Keyword.none_k;
	}

	static Keyword consume_keyword(StringBuilder ssb) {
		String ss = ssb.toString().toLowerCase();
		// cat range keywords
		if (ss.startsWith("even")) { // note: strncmp
			ssb.delete(0, 4);
			return Keyword.even_k;
		} else if (ss.startsWith("odd")) { // note: strncmp
			ssb.delete(0, 3);
			return Keyword.odd_k;
		} else if (ss.startsWith("~")) {
			ssb.delete(0, 1);
			return Keyword.range_minus_k;
		} else {
			ssb.setLength(0);
			return is_keyword(ss);
		}
	}
}
