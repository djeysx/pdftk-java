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

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.text.WordUtils;
import org.openpdf.text.DocumentException;
import org.openpdf.text.pdf.AcroFields;
import org.openpdf.text.pdf.FdfWriter;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfStamper;
import org.openpdf.text.pdf.PdfWriter;

import com.gitlab.pdftk_java.pdf.PdfStreamUtils;

class TK_Session {

	boolean valid = false;
	boolean authorized = true;
	boolean inputPdfReadersOpened = false; // have inputPdf readers been opened?
	boolean verboseReporting = false;
	boolean askAboutWarnings = Pdftk.ASK_ABOUT_WARNINGS; // set default at compile-time

	static final String CREATOR = "pdftk-java " + Pdftk.PDFTK_VER;

	// pack input PDF in the order they're given on the command line
	ArrayList<InputPdf> inputPdf = new ArrayList<InputPdf>();
	// typedef vector< InputPdf >::size_type InputPdfIndex;

	// store input PDF handles here
	HashMap<String, Integer> inputPdfIndex = new HashMap<String, Integer>();

	InputPdf.PagesReader addReader(InputPdf inputPdf, boolean keepArtifacts) {
		InputPdf.PagesReader retVal = inputPdf.addReader(keepArtifacts, askAboutWarnings);
		// update session state
		authorized = authorized && inputPdf.authorized;
		return retVal;
	}

	InputPdf.PagesReader addReader(InputPdf inputPdf) {
		return addReader(inputPdf, false);
	}

	boolean openInputPdfReaders() {
		// try opening the input files and init inputPdf readers
		boolean openSuccess = true;

		if (!inputPdfReadersOpened) {
			if (operation == Keyword.FILTER && inputPdf.size() == 1) {
				// don't touch input pdf -- preserve artifacts
				openSuccess = (addReader(inputPdf.get(0), true) != null);
			} else {
				for (InputPdf it : inputPdf) {
					openSuccess = (addReader(it) != null) && openSuccess;
				}
			}
			inputPdfReadersOpened = openSuccess;
		}

		return openSuccess;
	}

	ArrayList<String> inputAttachFileFilename = new ArrayList<String>();
	int inputAttachFilePagenum = 0;
	String inputAttachFileRelation = "Unspecified";

	String updateInfoFilename = "";
	boolean updateInfoUtf8 = false;
	String updateXmpFilename = "";

	Keyword operation = Keyword.NONE;

	ArrayList<ArrayList<PageRef>> pageSeq = new ArrayList<ArrayList<PageRef>>(); // one vector for each given page
																					// range

	String formDataFilename = "";
	String backgroundFilename = "";
	String stampFilename = "";
	String replacementFont = null;
	String outputFilename = "";
	boolean outputUtf8 = false;
	String outputOwnerPw = "";
	String outputUserPw = "";
	int outputUserPerms = 0;
	boolean multiStamp = false; // use all pages of input stamp PDF, not just the first
	boolean multiBackground = false; // use all pages of input background PDF, not just the first
	boolean outputUncompress = false;
	boolean outputCompress = false;
	boolean outputFlatten = false;
	boolean outputNeedAppearances = false;
	boolean outputDropXfa = false;
	boolean outputDropXmp = false;
	boolean outputKeepFirstId = false;
	boolean outputKeepFinalId = false;
	boolean catFullPdfs = true; // we are merging entire docs, not select pages

	enum EncryptionStrength {
		NONE(PdfWriter.ENCRYPTION_NONE, PdfWriter.VERSION_1_2), // 1.1 probably okay, here
		RC4_40(PdfWriter.STANDARD_ENCRYPTION_40, PdfWriter.VERSION_1_3), // 1.1 probably okay, here
		RC4_128(PdfWriter.STANDARD_ENCRYPTION_128, PdfWriter.VERSION_1_4),
		AES128(PdfWriter.ENCRYPTION_AES_128, PdfWriter.VERSION_1_6),
		AES256(PdfWriter.ENCRYPTION_AES_256_V3, PdfWriter.VERSION_2_0);

		final int value;
		final String pdfVersion;

		EncryptionStrength(int value, String pdfVersion) {
			this.value = value;
			this.pdfVersion = pdfVersion;
		}
	};

	EncryptionStrength outputEncryptionStrength = EncryptionStrength.NONE;

	byte[] outputOwnerPwPdfdoc = new byte[0];
	byte[] outputUserPwPdfdoc = new byte[0];

	class Parser {
		ArgState argState = ArgState.INPUT_FILES;
		String argv;
		Keyword argKeyword = Keyword.NONE;

		// set one and only one to true when p/w used; use to
		// enforce rule that either all p/w use handles or no p/w use handles
		boolean passwordUsingHandlesNot = false;
		boolean passwordUsingHandles = false;

		int passwordInputPdfIndex = 0;

		boolean failed = false;

		void parse(String[] args) {
			// first, look for our "dont_ask" or "do_ask" keywords, since this
			// setting must be known before we begin opening documents, etc.
			for (String argv : args) {
				Keyword kw = Keyword.isKeyword(argv);
				if (kw == Keyword.DONT_ASK) {
					askAboutWarnings = false;
				} else if (kw == Keyword.DO_ASK) {
					askAboutWarnings = true;
				}
			}

			// iterate over cmd line arguments
			for (String arg : args) {
				argv = arg;

				if (failed || argState == ArgState.DONE)
					break;
				argKeyword = Keyword.isKeyword(argv);

				// these keywords can be false hits because of their loose matching requirements;
				// since they are suffixes to page ranges, their appearance here is most likely a false
				// match;
				if (argKeyword == Keyword.EVEN || argKeyword == Keyword.ODD) {
					argKeyword = Keyword.NONE;
				}
				switch (argState) {
				case INPUT_FILES:
				case INPUT_PW:
					parseStateInput();
					break;
				case PAGE_SEQ:
					parseStatePageSeq();
					break;
				case FORM_DATA_FILENAME:
					parseStateFormDataFilename();
					break;
				case ATTACH_FILE_FILENAME:
					parseStateAttachFileFilename();
					break;
				case ATTACH_FILE_PAGENUM:
					parseStateAttachFilePagenum();
					break;
				case ATTACH_FILE_RELATION:
					parseStateAttachFileRelation();
					break;
				case UPDATE_INFO_FILENAME:
					parseStateUpdateInfoFilename();
					break;
				case OUTPUT:
					parseStateOutput();
					break;
				case OUTPUT_FILENAME:
					parseStateOutputFilename();
					break;
				case OUTPUT_ARGS:
					parseStateOutputArgs();
					break;
				case OUTPUT_OWNER_PW:
					parseStateOutputOwnerPw();
					break;
				case OUTPUT_USER_PW:
					parseStateOutputUserPw();
					break;
				case OUTPUT_USER_PERMS:
					parseStateOutputUserPerms();
					break;
				case BACKGROUND_FILENAME:
					parseStateBackgroundFilename();
					break;
				case STAMP_FILENAME:
					parseStateStampFilename();
					break;
				case REPLACEMENT_FONT_FILENAME:
					parseStateReplacementFontFilename();
					break;
				default:
					// error
					System.err.println("Internal Error: Unexpected argState.  Exiting.");
					failed = true;
					break;
				} // end: switch(argState)
			} // end: iterate over command-line arguments

			if (failed) {
				System.err.println("Errors encountered.  No output created.");
				valid = false;

				inputPdf.clear();

				// preserve other data members for diagnostic dump
			} else {
				valid = true;

				if (!inputPdfReadersOpened) {
					openInputPdfReaders();
				}
			}
		}

		void parseStateInput() {
			// look for keywords that would advance our state,
			// and then handle the specifics of the above cases

			if (argKeyword == Keyword.INPUT_PW) { // input PDF passwords keyword

				argState = ArgState.INPUT_PW;
			} else if (argKeyword == Keyword.CAT) {
				operation = Keyword.CAT;
				argState = ArgState.PAGE_SEQ; // collect page sequeces
			} else if (argKeyword == Keyword.SHUFFLE) {
				operation = Keyword.SHUFFLE;
				argState = ArgState.PAGE_SEQ; // collect page sequeces
			} else if (argKeyword == Keyword.BURST) {
				operation = Keyword.BURST;
				argState = ArgState.OUTPUT_ARGS; // makes "output <fn>" bit optional
			} else if (argKeyword == Keyword.FILTER) {
				operation = Keyword.FILTER;
				argState = ArgState.OUTPUT; // look for an output filename
			} else if (argKeyword == Keyword.DUMP_DATA) {
				operation = Keyword.DUMP_DATA;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.DUMP_DATA_UTF8) {
				operation = Keyword.DUMP_DATA;
				outputUtf8 = true;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.DUMP_DATA_FIELDS) {
				operation = Keyword.DUMP_DATA_FIELDS;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.DUMP_DATA_FIELDS_UTF8) {
				operation = Keyword.DUMP_DATA_FIELDS;
				outputUtf8 = true;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.DUMP_DATA) {
				operation = Keyword.DUMP_DATA;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.DUMP_DATA_ANNOTS) {
				operation = Keyword.DUMP_DATA_ANNOTS;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.GENERATE_FDF) {
				operation = Keyword.GENERATE_FDF;
				outputUtf8 = true;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.FILL_FORM) {
				operation = Keyword.FILTER;
				argState = ArgState.FORM_DATA_FILENAME; // look for an FDF filename
			} else if (argKeyword == Keyword.ATTACH_FILE) {
				operation = Keyword.FILTER;
				argState = ArgState.ATTACH_FILE_FILENAME;
			} else if (argKeyword == Keyword.ATTACH_FILE_TO_PAGE) {
				argState = ArgState.ATTACH_FILE_PAGENUM;
			} else if (argKeyword == Keyword.ATTACH_FILE_RELATION) {
				argState = ArgState.ATTACH_FILE_RELATION;
			} else if (argKeyword == Keyword.UNPACK_FILES) {
				operation = Keyword.UNPACK_FILES;
				argState = ArgState.OUTPUT;
			} else if (argKeyword == Keyword.UPDATE_INFO) {
				operation = Keyword.FILTER;
				updateInfoUtf8 = false;
				argState = ArgState.UPDATE_INFO_FILENAME;
			} else if (argKeyword == Keyword.UPDATE_INFO_UTF8) {
				operation = Keyword.FILTER;
				updateInfoUtf8 = true;
				argState = ArgState.UPDATE_INFO_FILENAME;
			}
			/*
			 * else if( argKeyword== UPDATE_XMP ) { operation= FILTER; argState= UPDATE_XMP_FILENAME; }
			 */
			else if (argKeyword == Keyword.BACKGROUND) {
				operation = Keyword.FILTER;
				argState = ArgState.BACKGROUND_FILENAME;
			} else if (argKeyword == Keyword.MULTIBACKGROUND) {
				operation = Keyword.FILTER;
				multiBackground = true;
				argState = ArgState.BACKGROUND_FILENAME;
			} else if (argKeyword == Keyword.STAMP) {
				operation = Keyword.FILTER;
				argState = ArgState.STAMP_FILENAME;
			} else if (argKeyword == Keyword.MULTISTAMP) {
				operation = Keyword.FILTER;
				multiStamp = true;
				argState = ArgState.STAMP_FILENAME;
			} else if (argKeyword == Keyword.ROTATE) {
				operation = Keyword.FILTER;
				argState = ArgState.PAGE_SEQ; // collect page sequeces
			} else if (argKeyword == Keyword.OUTPUT) { // we reached the output section
				argState = ArgState.OUTPUT_FILENAME;
			} else if (argKeyword == Keyword.NONE) {
				// here is where the two cases (INPUT_FILES, INPUT_PW) diverge

				String handle, data;
				{
					Pattern p = Pattern.compile("(?:([A-Z]+)=)?(.*)", Pattern.DOTALL);
					Matcher m = p.matcher(argv);
					m.matches();
					handle = m.group(1);
					data = m.group(2);
				}
				if (argState == ArgState.INPUT_FILES) {
					parseStateInputFiles(handle, data);
				} else if (argState == ArgState.INPUT_PW) {
					parseStateInputPw(handle, data);
				} else { // error
					System.err.println("Error: Internal error: unexpected argState.  Exiting.");
					failed = true;
				}
			} else { // error: unexpected keyword; remark and set failed
				System.err.println("Error: Unexpected command-line data: ");
				System.err.println("      " + argv);
				if (argState == ArgState.INPUT_FILES) {
					System.err.println("   where we were expecting an input PDF filename,");
					System.err.println("   operation (e.g. \"cat\") or \"input_pw\".  Exiting.");
				} else {
					System.err.println("   where we were expecting an input PDF password");
					System.err.println("   or operation (e.g. \"cat\").  Exiting.");
				}
				failed = true;
			}
		}

		void parseStateInputFiles(String handle, String data) {
			// INPUT_FILES:
			// expecting input handle=filename pairs, or
			// an input filename w/o a handle
			//
			// treat argv[ii] like an optional input handle and filename
			// like this: [<handle>=]<filename>

			InputPdf inputPdfEntry = new InputPdf();
			inputPdfEntry.filename = data;

			if (handle == null) { // no handle
				inputPdf.add(inputPdfEntry);
			} else { // use given handle for filename; test, first

				// look up handle
				Integer it = inputPdfIndex.get(handle);
				if (it != null) { // error: alreay in use

					System.err.println("Error: Handle given here: ");
					System.err.println("      " + argv);
					System.err.println("   is already associated with: ");
					System.err.println("      " + inputPdf.get(it).filename);
					System.err.println("   Exiting.");
					failed = true;
				} else { // add handle/filename association
					inputPdf.add(inputPdfEntry);
					inputPdfIndex.put(handle, inputPdf.size() - 1);
				}
			}
		} // end: argState== INPUT_FILES

		void parseStateInputPw(String handle, String data) {
			// expecting input handle=password pairs, or
			// an input PDF password w/o a handle
			//
			// treat argv[ii] like an input handle and password
			// like this <handle>=<password>; if no handle is
			// given, assign passwords to input in order;

			// if handles not used for input PDFs, then assume
			// any equals signs found in p/w are part of p/w
			if (inputPdfIndex.size() == 0) {
				handle = null;
				data = argv;
			}

			if (handle == null) { // no equal sign; try using default handles
				if (passwordUsingHandles) { // error: expected a handle

					System.err.println("Error: Expected a user-supplied handle for this input");
					System.err.println("   PDF password: " + argv);
					System.err.println();
					System.err.println("   Handles must be supplied with ~all~ input");
					System.err.println("   PDF passwords, or with ~no~ input PDF passwords.");
					System.err.println("   If no handles are supplied, then passwords are applied");
					System.err.println("   according to input PDF order.");
					System.err.println();
					System.err.println("   Handles are given like this: <handle>=<password>, and");
					System.err.println("   they must be one or more upper-case letters.");
					failed = true;
				} else {
					passwordUsingHandlesNot = true;

					if (passwordInputPdfIndex < inputPdf.size()) {
						Pdftk.warnIfArgumentIsPassword(argv);
						inputPdf.get(passwordInputPdfIndex).password = argv;
						++passwordInputPdfIndex;
					} else { // error
						System.err.println("Error: more input passwords than input PDF documents.");
						System.err.println("   Exiting.");
						failed = true;
					}
				}
			} else { // handle given; use for password
				if (passwordUsingHandlesNot) { // error; remark and set failed

					System.err.println("Error: Expected ~no~ user-supplied handle for this input");
					System.err.println("   PDF password: " + argv);
					System.err.println();
					System.err.println("   Handles must be supplied with ~all~ input");
					System.err.println("   PDF passwords, or with ~no~ input PDF passwords.");
					System.err.println("   If no handles are supplied, then passwords are applied");
					System.err.println("   according to input PDF order.");
					System.err.println();
					System.err.println("   Handles are given like this: <handle>=<password>, and");
					System.err.println("   they must be one or more upper-case letters.");
					failed = true;
				} else {
					passwordUsingHandles = true;

					// look up this handle
					Integer it = inputPdfIndex.get(handle);
					if (it != null) { // found

						if (inputPdf.get(it).password.isEmpty()) {
							Pdftk.warnIfArgumentIsPassword(data);
							inputPdf.get(it).password = data; // set
						} else { // error: password already given

							System.err.println("Error: Handle given here: ");
							System.err.println("      " + argv);
							System.err.println("   is already associated with this password: ");
							System.err.println("      " + inputPdf.get(it).password);
							System.err.println("   Exiting.");
							failed = true;
						}
					} else { // error: no input file matches this handle

						System.err.println("Error: Password handle: " + argv);
						System.err.println("   is not associated with an input PDF file.");
						System.err.println("   Exiting.");
						failed = true;
					}
				}
			}
		} // end: argState== INPUT_PW

		void parseStatePageSeq() {
			if (pageSeq.isEmpty()) {
				// we just got here; validate input filenames

				if (inputPdf.isEmpty()) { // error; remark and set failed
					System.err.println("Error: No input files.  Exiting.");
					failed = true;
					return;
				}

				// try opening input PDF readers
				if (!openInputPdfReaders()) { // failure
					failed = true;
					return;
				}
			} // end: first pass init. pdf files

			if (argKeyword == Keyword.OUTPUT) {
				argState = ArgState.OUTPUT_FILENAME; // advance state
			} else if (argKeyword == Keyword.NONE) { // treat argv[ii] like a page sequence

				boolean evenPages = false;
				boolean oddPages = false;
				StringBuilder unparsed = new StringBuilder(argv);
				HashSet<Integer> exclude = new HashSet<Integer>();

				Pattern handleRegex = Pattern.compile("([A-Z]*)");
				Matcher m = handleRegex.matcher(unparsed.toString());
				m.lookingAt();
				String handle = m.group();
				unparsed.delete(m.start(), m.end());
				int rangePdfIndex = 0;
				{ // defaults to first input document
					if (!handle.isEmpty()) {
						// validate handle
						Integer it = inputPdfIndex.get(handle);
						if (it == null) { // error

							System.err.println("Error: Given handle has no associated file: ");
							System.err.println("   " + handle + ", used here: " + argv);
							System.err.println("   Exiting.");
							failed = true;
							return;
						} else {
							rangePdfIndex = it;
						}
					}
				}
				int numPages = inputPdf.get(rangePdfIndex).numPages;

				PageRange pageNum = new PageRange(numPages, argv);
				if (!pageNum.parse(unparsed)) {
					failed = true;
					return;
				}

				// DF declare rotate vars
				PageRotate pageRotate = PageRotate.NORTH;
				boolean pageRotateAbsolute = false;

				// trailing keywords (excluding "end" which should have been handled above)
				// possibly more than one keyword, e.g., 3-endevenwest
				while (unparsed.length() > 0) {
					// read keyword
					argKeyword = Keyword.consumeKeyword(unparsed);
					if (argKeyword == Keyword.EVEN) {
						evenPages = true;
					} else if (argKeyword == Keyword.ODD) {
						oddPages = true;
					} else if (argKeyword == Keyword.ROT_NORTH) {
						pageRotate = PageRotate.NORTH; // rotate 0
						pageRotateAbsolute = true;
					} else if (argKeyword == Keyword.ROT_EAST) {
						pageRotate = PageRotate.EAST; // rotate 90
						pageRotateAbsolute = true;
					} else if (argKeyword == Keyword.ROT_SOUTH) {
						pageRotate = PageRotate.SOUTH; // rotate 180
						pageRotateAbsolute = true;
					} else if (argKeyword == Keyword.ROT_WEST) {
						pageRotate = PageRotate.WEST; // rotate 270
						pageRotateAbsolute = true;
					} else if (argKeyword == Keyword.ROT_LEFT) {
						pageRotate = PageRotate.WEST; // rotate -90
						pageRotateAbsolute = false;
					} else if (argKeyword == Keyword.ROT_RIGHT) {
						pageRotate = PageRotate.EAST; // rotate +90
						pageRotateAbsolute = false;
					} else if (argKeyword == Keyword.ROT_UPSIDE_DOWN) {
						pageRotate = PageRotate.SOUTH; // rotate +180
						pageRotateAbsolute = false;
					} else if (argKeyword == Keyword.RANGE_MINUS) {
						PageRange excludeRange = new PageRange(numPages, argv);
						if (excludeRange.parse(unparsed)) {
							for (int i = excludeRange.beg; i <= excludeRange.end; ++i) {
								exclude.add(i);
							}
						} else {
							System.err.println("Error: Unexpected/invalid range in input after '~':");
							System.err.println("   " + argv);
							System.err.println("   Exiting.");
						}
					} else { // error
						System.err.println("Error: Unexpected text in page range end, here: ");
						System.err.println("   " + argv /* (argv[ii]+ jj) */);
						System.err.println("   Exiting.");
						System.err.println("   Acceptable keywords, for example: \"even\" or \"odd\".");
						System.err.println("   To rotate pages, use: \"north\" \"south\" \"east\"");
						System.err.println("       \"west\" \"left\" \"right\" or \"down\"");
						failed = true;
						return;
					}
				}

				////
				// pack this range into our pageSeq;

				if (pageNum.beg == 0 && pageNum.end == 0) { // ref the entire document
					pageNum.beg = 1;
					pageNum.end = inputPdf.get(rangePdfIndex).numPages;

					// test that it's a /full/ pdf
					catFullPdfs = catFullPdfs && (!evenPages && !oddPages) && exclude.isEmpty();
				} else if (pageNum.beg == 0 || pageNum.end == 0) { // error
					System.err.println("Error: Input page numbers include 0 (zero)");
					System.err.println("   The first PDF page is 1 (one)");
					System.err.println("   Exiting.");
					failed = true;
					return;
				} else // the user specified select pages
					catFullPdfs = false;

				ArrayList<PageRef> tempPageSeq = new ArrayList<PageRef>();
				boolean reverseSequence = (pageNum.end < pageNum.beg);
				if (reverseSequence) { // swap
					int temp = pageNum.end;
					pageNum.end = pageNum.beg;
					pageNum.beg = temp;
				}

				for (int kk = pageNum.beg; kk <= pageNum.end; ++kk) {
					if (evenPages && (kk % 2 != 0))
						continue;
					if (oddPages && (kk % 2 != 1))
						continue;
					if (exclude.contains(kk))
						continue;
					if (kk > numPages) { // error; break later to get most feedback
						System.err.println("Error: Page number: " + kk);
						System.err.println("   does not exist in file: " + inputPdf.get(rangePdfIndex).filename);
						failed = true;
						continue;
					}

					// look to see if this page of this document
					// has already been referenced; if it has,
					// create a new reader; associate this page
					// with a reader;

					boolean associated = false;
					for (InputPdf.PagesReader it : inputPdf.get(rangePdfIndex).readers) {
						if (!it.first.contains(kk)) { // kk not assoc. w/ this reader
							it.first.add(kk); // create association
							associated = true;
							break;
						}
					}

					if (!associated) {
						// need to create a new reader for kk
						InputPdf.PagesReader newReader = addReader(inputPdf.get(rangePdfIndex));
						if (newReader != null) {
							newReader.first.add(kk);
						} else {
							System.err.println("Internal Error: unable to add reader");
							failed = true;
							break;
						}
					}

					tempPageSeq.add(new PageRef(rangePdfIndex, kk, pageRotate, pageRotateAbsolute)); // DF rotate
				}
				if (failed)
					return;

				if (reverseSequence) {
					Collections.reverse(tempPageSeq);
				}

				pageSeq.add(tempPageSeq);

			} else { // error
				System.err.println("Error: expecting page ranges.  Instead, I got:");
				System.err.println("   " + argv);
				failed = true;
				return;
			}
		}

		void parseStateFormDataFilename() {
			if (argKeyword == Keyword.NONE) { // treat argv[ii] like an FDF file filename

				if (formDataFilename.isEmpty()) {
					formDataFilename = argv;
				} else { // error
					System.err.println("Error: Multiple fill_form filenames given: ");
					System.err.println("   " + formDataFilename + " and " + argv);
					System.err.println("Exiting.");
					failed = true;
					return;
				}

				// advance state
				argState = ArgState.OUTPUT; // look for an output filename
			} else { // error
				System.err.println("Error: expecting a form data filename,");
				System.err.println("   instead I got this keyword: " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}
		} // end: case FORM_DATA_FILENAME

		void parseStateAttachFileFilename() {
			// keep packing filenames until we reach an expected keyword

			if (argKeyword == Keyword.ATTACH_FILE_TO_PAGE) {
				argState = ArgState.ATTACH_FILE_PAGENUM; // advance state
			} else if (argKeyword == Keyword.ATTACH_FILE_RELATION) {
				argState = ArgState.ATTACH_FILE_RELATION; // advance state
			} else if (argKeyword == Keyword.OUTPUT) {
				argState = ArgState.OUTPUT_FILENAME; // advance state
			} else if (argKeyword == Keyword.NONE) {
				// pack argv[ii] into our list of attachment filenames
				inputAttachFileFilename.add(argv);
			} else { // error
				System.err.println("Error: expecting an attachment filename,");
				System.err.println("   instead I got this keyword: " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}
		}

		void parseStateAttachFilePagenum() {
			if (argv.equals("PROMPT")) { // query the user, later
				inputAttachFilePagenum = -1;
			} else if (argv.equals("end")) { // attach to the final page
				inputAttachFilePagenum = -2;
			} else {
				try {
					inputAttachFilePagenum = Integer.parseInt(argv);
				} catch (NumberFormatException e) { // error
					System.err.println("Error: expecting a (1-based) page number.  Instead, I got:");
					System.err.println("   " + argv);
					System.err.println("Exiting.");
					failed = true;
				}
			}

			// advance state
			argState = ArgState.OUTPUT; // look for an output filename
		} // end: case ATTACH_FILE_PAGENUM

		void parseStateAttachFileRelation() {
			if (argv.matches("(?i)Source|Data|Alternative|Supplement|Unspecified")) {
				argv = WordUtils.capitalizeFully(argv);
			} else {
				System.err.println("Warning: non-standard attachment relationship: " + argv + ".");
			}
			inputAttachFileRelation = argv;

			// advance state
			argState = ArgState.OUTPUT; // look for an output filename
		}

		void parseStateUpdateInfoFilename() {
			if (argKeyword == Keyword.NONE) {
				if (updateInfoFilename.isEmpty()) {
					updateInfoFilename = argv;
				} else { // error
					System.err.println("Error: Multiple update_info filenames given: ");
					System.err.println("   " + updateInfoFilename + " and " + argv);
					System.err.println("Exiting.");
					failed = true;
					return;
				}
			} else { // error
				System.err.println("Error: expecting an INFO file filename,");
				System.err.println("   instead I got this keyword: " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// advance state
			argState = ArgState.OUTPUT; // look for an output filename
		} // end: case UPDATE_INFO_FILENAME

		/*
		 * case UPDATE_XMP_FILENAME : { if( argKeyword== NONE ) { if( updateXmpFilename.empty() ) {
		 * updateXmpFilename= argv[ii]; } else { // error cerr << "Error: Multiple update_xmp filenames given: " <<
		 * endl; cerr << "   " << updateXmpFilename << " and " << argv[ii] << endl; cerr << "Exiting." << endl;
		 * failed= true; break; } } else { // error cerr << "Error: expecting an XMP file filename," << endl; cerr <<
		 * "   instead I got this keyword: " << argv[ii] << endl; cerr << "Exiting." << endl; failed= true; break; }
		 * 
		 * // advance state argState= OUTPUT; // look for an output filename
		 * 
		 * } // end: case UPDATE_XMP_FILENAME break;
		 */

		void parseStateOutput() {
			if (inputPdf.isEmpty()) { // error; remark and set failed
				System.err.println("Error: No input files.  Exiting.");
				failed = true;
				return;
			}

			if (argKeyword == Keyword.OUTPUT) {
				argState = ArgState.OUTPUT_FILENAME; // advance state
			} else { // error
				System.err.println("Error: expecting \"output\" keyword.  Instead, I got:");
				System.err.println("   " + argv);
				failed = true;
				return;
			}
		}

		void parseStateOutputFilename() {
			// we have closed all possible input operations and arguments;
			// see if we should perform any default action based on the input state
			//
			if (operation == Keyword.NONE) {
				if (1 < inputPdf.size()) {
					// no operation given for multiple input PDF, so combine them
					operation = Keyword.CAT;
				} else {
					operation = Keyword.FILTER;
				}
			}

			// try opening input PDF readers (in case they aren't already)
			if (!openInputPdfReaders()) { // failure
				failed = true;
				return;
			}

			if ((operation == Keyword.CAT || operation == Keyword.SHUFFLE)) {
				if (pageSeq.isEmpty()) {
					// combining pages, but no sequences given; merge all input PDFs in order
					for (int ii = 0; ii < inputPdf.size(); ++ii) {
						InputPdf inputPdfEntry = inputPdf.get(ii);

						ArrayList<PageRef> tempPageSeq = new ArrayList<PageRef>();
						for (int jj = 1; jj <= inputPdfEntry.numPages; ++jj) {
							tempPageSeq.add(new PageRef(ii, jj)); // DF rotate
							inputPdfEntry.readers.get(inputPdfEntry.readers.size() - 1).first.add(jj); // create association
						}
						pageSeq.add(tempPageSeq);
					}
				}
				/*
				 * no longer necessary -- are upstream testing is smarter else { // page ranges or docs (e.g. A B A)
				 * were given catFullPdfs= false; // TODO: handle cat A B A case for bookmarks }
				 */
			}

			if (outputFilename.isEmpty()) {
				outputFilename = argv;

				if (!outputFilename.equals("-")) { // input and output may both be "-" (stdin and stdout)
					// simple-minded test to see if output matches an input filename
					for (InputPdf it : inputPdf) {
						if (it.filename.equals(outputFilename)) {
							System.err.println("Error: The given output filename: " + outputFilename);
							System.err.println("   matches an input filename.  Exiting.");
							failed = true;
							break;
						}
					}
				}
			} else { // error
				System.err.println("Error: Multiple output filenames given: ");
				System.err.println("   " + outputFilename + " and " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// advance state
			argState = ArgState.OUTPUT_ARGS;
		}

		void parseStateOutputArgs() {
			// output args are order-independent but must follow "output <fn>", if present;
			// we are expecting any of these keywords:
			// OWNER_PW, USER_PW, USER_PERMS ...
			// added OUTPUT case in pdftk 1.10; this permits softer "output <fn>" enforcement
			//

			ArgStateMutable argStateM = new ArgStateMutable();
			argStateM.value = argState;
			if (handleSomeOutputOptions(argKeyword, argStateM)) {
				argState = argStateM.value;
			} else {
				System.err.println("Error: Unexpected data in output section: ");
				System.err.println("      " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}
		}

		void parseStateOutputOwnerPw() {
			if (outputOwnerPw.isEmpty()) {

				if (argv.equals("PROMPT") || !argv.equals(outputUserPw)) {
					Pdftk.warnIfArgumentIsPassword(argv);
					outputOwnerPw = argv;
				} else { // error: identical user and owner password
					// are interpreted by Acrobat (per the spec.) that
					// the doc has no owner password
					System.err.println("Error: The user and owner passwords are the same.");
					System.err.println("   PDF Viewers interpret this to mean your PDF has");
					System.err.println("   no owner password, so they must be different.");
					System.err.println("   Or, supply no owner password to pdftk if this is");
					System.err.println("   what you desire.");
					System.err.println("Exiting.");
					failed = true;
					return;
				}
			} else { // error: we already have an output owner pw
				System.err.println("Error: Multiple output owner passwords given: ");
				System.err.println("   " + outputOwnerPw + " and " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// revert state
			argState = ArgState.OUTPUT_ARGS;
		}

		void parseStateOutputUserPw() {
			if (outputUserPw.isEmpty()) {
				if (argv.equals("PROMPT") || !outputOwnerPw.equals(argv)) {
					Pdftk.warnIfArgumentIsPassword(argv);
					outputUserPw = argv;
				} else { // error: identical user and owner password
					// are interpreted by Acrobat (per the spec.) that
					// the doc has no owner password
					System.err.println("Error: The user and owner passwords are the same.");
					System.err.println("   PDF Viewers interpret this to mean your PDF has");
					System.err.println("   no owner password, so they must be different.");
					System.err.println("   Or, supply no owner password to pdftk if this is");
					System.err.println("   what you desire.");
					System.err.println("Exiting.");
					failed = true;
					return;
				}
			} else { // error: we already have an output user pw
				System.err.println("Error: Multiple output user passwords given: ");
				System.err.println("   " + outputUserPw + " and " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// revert state
			argState = ArgState.OUTPUT_ARGS;
		}

		void parseStateOutputUserPerms() {
			// we may be given any number of permission arguments,
			// so keep an eye out for other, state-altering keywords
			ArgStateMutable argStateM = new ArgStateMutable();
			argStateM.value = argState;
			if (handleSomeOutputOptions(argKeyword, argStateM)) {
				argState = argStateM.value;
				return;
			}

			switch (argKeyword) {

			// possible permissions
			case PERM_PRINTING:
				// if both PERM_PRINTING and PERM_DEGRADED_PRINTING
				// are given, then PERM_PRINTING wins;
				outputUserPerms |= PdfWriter.ALLOW_PRINTING;
				break;
			case PERM_MODIFY_CONTENTS:
				// Acrobat 5 and 6 don't set both bits, even though
				// they both respect AllowModifyContents --> AllowAssembly;
				// so, no harm in this;
				outputUserPerms |= (PdfWriter.ALLOW_MODIFY_CONTENTS | PdfWriter.ALLOW_ASSEMBLY);
				break;
			case PERM_COPY_CONTENTS:
				// Acrobat 5 _does_ allow the user to allow copying contents
				// yet hold back screen reader perms; this is counter-intuitive,
				// and Acrobat 6 does not allow Copy w/o SceenReaders;
				outputUserPerms |= (PdfWriter.ALLOW_COPY | PdfWriter.ALLOW_SCREENREADERS);
				break;
			case PERM_MODIFY_ANNOTATIONS:
				outputUserPerms |= (PdfWriter.ALLOW_MODIFY_ANNOTATIONS | PdfWriter.ALLOW_FILL_IN);
				break;
			case PERM_FILLIN:
				outputUserPerms |= PdfWriter.ALLOW_FILL_IN;
				break;
			case PERM_SCREEN_READERS:
				outputUserPerms |= PdfWriter.ALLOW_SCREENREADERS;
				break;
			case PERM_ASSEMBLY:
				outputUserPerms |= PdfWriter.ALLOW_ASSEMBLY;
				break;
			case PERM_DEGRADED_PRINTING:
				outputUserPerms |= PdfWriter.ALLOW_DEGRADED_PRINTING;
				break;
			case PERM_ALL:
				outputUserPerms = (PdfWriter.ALLOW_PRINTING | // top quality printing
						PdfWriter.ALLOW_MODIFY_CONTENTS | PdfWriter.ALLOW_COPY | PdfWriter.ALLOW_MODIFY_ANNOTATIONS
						| PdfWriter.ALLOW_FILL_IN | PdfWriter.ALLOW_SCREENREADERS | PdfWriter.ALLOW_ASSEMBLY);
				break;

			default: // error: unexpected matter
				System.err.println("Error: Unexpected data in output section: ");
				System.err.println("      " + argv);
				System.err.println("Exiting.");
				failed = true;
				break;
			}
		}

		void parseStateBackgroundFilename() {
			if (argKeyword == Keyword.NONE) {
				if (backgroundFilename.isEmpty()) {
					backgroundFilename = argv;
				} else { // error
					System.err.println("Error: Multiple background filenames given: ");
					System.err.println("   " + backgroundFilename + " and " + argv);
					System.err.println("Exiting.");
					failed = true;
					return;
				}
			} else { // error
				System.err.println("Error: expecting a PDF filename for background operation,");
				System.err.println("   instead I got this keyword: " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// revert state
			// this is more liberal than used with other operations, since we want
			// to preserve backward-compatibility with pdftk 1.00 where "background"
			// was documented as an output option; in pdftk 1.10 we changed it to
			// an operation
			argState = ArgState.OUTPUT_ARGS;
		}

		void parseStateStampFilename() {
			if (argKeyword == Keyword.NONE) {
				if (stampFilename.isEmpty()) {
					stampFilename = argv;
				} else { // error
					System.err.println("Error: Multiple stamp filenames given: ");
					System.err.println("   " + stampFilename + " and " + argv);
					System.err.println("Exiting.");
					failed = true;
					return;
				}
			} else { // error
				System.err.println("Error: expecting a PDF filename for stamp operation,");
				System.err.println("   instead I got this keyword: " + argv);
				System.err.println("Exiting.");
				failed = true;
				return;
			}

			// advance state
			argState = ArgState.OUTPUT; // look for an output filename
		}

		void parseStateReplacementFontFilename() {
			replacementFont = argv;
			argState = ArgState.OUTPUT_ARGS;
		}
	}

	void parse(String[] args) {
		new Parser().parse(args);
	}

	boolean isValid() {
		return (valid && (operation == Keyword.DUMP_DATA || operation == Keyword.DUMP_DATA_FIELDS
				|| operation == Keyword.DUMP_DATA_ANNOTS || operation == Keyword.GENERATE_FDF || authorized)
				&& !inputPdf.isEmpty() && inputPdfReadersOpened
				&& (operation == Keyword.CAT || operation == Keyword.SHUFFLE || operation == Keyword.BURST
						|| operation == Keyword.FILTER || operation == Keyword.DUMP_DATA
						|| operation == Keyword.DUMP_DATA_UTF8 || operation == Keyword.DUMP_DATA_FIELDS
						|| operation == Keyword.DUMP_DATA_FIELDS_UTF8 || operation == Keyword.DUMP_DATA_ANNOTS
						|| operation == Keyword.GENERATE_FDF || operation == Keyword.UNPACK_FILES)
				&&

				// these op.s require a single input PDF file
				(!(operation == Keyword.BURST || operation == Keyword.FILTER) || (inputPdf.size() == 1)) &&

				// these op.s do not require an output filename
				(operation == Keyword.BURST || operation == Keyword.DUMP_DATA
						|| operation == Keyword.DUMP_DATA_FIELDS || operation == Keyword.DUMP_DATA_ANNOTS
						|| operation == Keyword.GENERATE_FDF || operation == Keyword.UNPACK_FILES
						|| !outputFilename.isEmpty()));
	}

	void dumpSessionData() {
		if (!verboseReporting)
			return;

		if (!inputPdfReadersOpened) {
			System.out.println("Input PDF Open Errors");
			return;
		}

		//
		if (isValid()) {
			System.out.println("Command Line Data is valid.");
		} else {
			System.out.println("Command Line Data is NOT valid.");
		}

		// input files
		System.out.println();
		System.out.println("Input PDF Filenames & Passwords in Order\n( <filename>[, <password>] ) ");
		if (inputPdf.isEmpty()) {
			System.out.println("   No input PDF filenames have been given.");
		} else {
			for (InputPdf it : inputPdf) {
				System.out.print("   " + it.filename);
				if (!it.password.isEmpty()) {
					System.out.print(", " + it.password);
				}

				if (!it.authorized) {
					System.out.print(", OWNER OR USER PASSWORD REQUIRED, but not given (or incorrect)");
				}

				System.out.println();
			}
		}

		// operation
		System.out.println();
		System.out.println("The operation to be performed: ");
		switch (operation) {
		case CAT:
			System.out.println("   cat - Catenate given page ranges into a new PDF.");
			break;
		case SHUFFLE:
			System.out.println("   shuffle - Interleave given page ranges into a new PDF.");
			break;
		case BURST:
			System.out.println("   burst - Split a single, input PDF into individual pages.");
			break;
		case FILTER:
			System.out.println("   filter - Apply 'filters' to a single, input PDF based on output args.");
			System.out.println("      (When the operation is omitted, this is the default.)");
			break;
		case DUMP_DATA:
			System.out.println("   dump_data - Report statistics on a single, input PDF.");
			break;
		case DUMP_DATA_FIELDS:
			System.out.println("   dump_data_fields - Report form field data on a single, input PDF.");
			break;
		case DUMP_DATA_ANNOTS:
			System.out.println("   dump_data_annots - Report annotation data on a single, input PDF.");
			break;
		case GENERATE_FDF:
			System.out.println("   generate_fdf - Generate a dummy FDF file from a PDF.");
			break;
		case UNPACK_FILES:
			System.out.println("   unpack_files - Copy PDF file attachments into given directory.");
			break;
		case NONE:
			System.out.println("   NONE - No operation has been given.  See usage instructions.");
			break;
		default:
			System.out.println("   INTERNAL ERROR - An unexpected operation has been given.");
			break;
		}

		// pages
		/*
		 * cout << endl; cout << "The following pages will be operated on, in the given order." << endl; if(
		 * pageSeq.empty() ) { cout << "   No pages or page ranges have been given." << endl; } else { for( vector<
		 * PageRef >::const_iterator it= pageSeq.begin(); it!= pageSeq.end(); ++it ) { map< string, InputPdf
		 * >::const_iterator jt= inputPdf.find( it->handle ); if( jt!= inputPdf.end() ) { cout << "   Handle: "
		 * << it->handle << "  File: " << jt->second.filename; cout << "  Page: " << it->pageNum << endl; } else
		 * { // error cout << "   Internal Error: handle not found in inputPdf: " << it->handle << endl; } } }
		 */

		// output file; may be PDF or text
		System.out.println();
		System.out.println("The output file will be named:");
		if (outputFilename.isEmpty()) {
			System.out.println("   No output filename has been given.");
		} else {
			System.out.println("   " + outputFilename);
		}

		// output encryption
		System.out.println();
		boolean outputEncrypted = outputEncryptionStrength != EncryptionStrength.NONE
				|| !outputUserPw.isEmpty() || !outputOwnerPw.isEmpty();

		System.out.println("Output PDF encryption settings:");
		if (outputEncrypted) {
			System.out.println("   Output PDF will be encrypted.");

			switch (outputEncryptionStrength) {
			case NONE:
				System.out.println("   Encryption strength not given. Defaulting to: AES 128 bits.");
				break;
			case RC4_40:
				System.out.println("   Given output encryption strength: RC4 40 bits");
				break;
			case RC4_128:
				System.out.println("   Given output encryption strength: RC4 128 bits");
				break;
			case AES128:
				System.out.println("   Given output encryption strength: AES 128 bits");
				break;
			case AES256:
				System.out.println("   Given output encryption strength: AES 256 bits");
			}

			System.out.println();
			{
				if (outputUserPw.isEmpty())
					System.out.println("   No user password given.");
				else
					System.out.println("   Given user password: " + outputUserPw);
				if (outputOwnerPw.isEmpty())
					System.out.println("   No owner password given.");
				else
					System.out.println("   Given owner password: " + outputOwnerPw);
				//
				// the printing section: Top Quality or Degraded, but not both;
				// AllowPrinting is a superset of both flag settings
				if ((outputUserPerms & PdfWriter.ALLOW_PRINTING) == PdfWriter.ALLOW_PRINTING)
					System.out.println("   ALLOW Top Quality Printing");
				else if ((outputUserPerms & PdfWriter.ALLOW_PRINTING) == PdfWriter.ALLOW_DEGRADED_PRINTING)
					System.out.println("   ALLOW Degraded Printing (Top-Quality Printing NOT Allowed)");
				else
					System.out.println("   Printing NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_MODIFY_CONTENTS) == PdfWriter.ALLOW_MODIFY_CONTENTS)
					System.out.println("   ALLOW Modifying of Contents");
				else
					System.out.println("   Modifying of Contents NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_COPY) == PdfWriter.ALLOW_COPY)
					System.out.println("   ALLOW Copying of Contents");
				else
					System.out.println("   Copying of Contents NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_MODIFY_ANNOTATIONS) == PdfWriter.ALLOW_MODIFY_ANNOTATIONS)
					System.out.println("   ALLOW Modifying of Annotations");
				else
					System.out.println("   Modifying of Annotations NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_FILL_IN) == PdfWriter.ALLOW_FILL_IN)
					System.out.println("   ALLOW Fill-In");
				else
					System.out.println("   Fill-In NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_SCREENREADERS) == PdfWriter.ALLOW_SCREENREADERS)
					System.out.println("   ALLOW Screen Readers");
				else
					System.out.println("   Screen Readers NOT Allowed");
				if ((outputUserPerms & PdfWriter.ALLOW_ASSEMBLY) == PdfWriter.ALLOW_ASSEMBLY)
					System.out.println("   ALLOW Assembly");
				else
					System.out.println("   Assembly NOT Allowed");
			}
		} else {
			System.out.println("   Output PDF will not be encrypted.");
		}

		// compression filter
		System.out.println();
		if (operation != Keyword.FILTER || outputEncrypted || !(outputCompress || outputUncompress)) {
			System.out.println("No compression or uncompression being performed on output.");
		} else {
			if (outputCompress) {
				System.out.println("Compression will be applied to some PDF streams.");
			} else {
				System.out.println("Some PDF streams will be uncompressed.");
			}
		}
	}

	static void applyRotationToPage(PdfReader reader, int pageNum, int rotation, boolean absolute) {
		// DF rotate
		PdfDictionary page = reader.getPageN(pageNum);
		if (!absolute) {
			rotation = reader.getPageRotation(pageNum) + rotation;
		}
		rotation = rotation % 360;
		page.remove(PdfName.ROTATE);
		if (rotation != PageRotate.NORTH.value) { // default rotation
			page.put(PdfName.ROTATE, new PdfNumber(rotation));
		}
	}

	// Pre-processes all input reader streams for compress/uncompress before writing.
	void prepareReaders() {
		if (!outputUncompress && !outputCompress)
			return;
		for (InputPdf pdf : inputPdf) {
			for (InputPdf.PagesReader pr : pdf.readers) {
				PdfStreamUtils.processAllStreams(pr.second, outputUncompress, outputCompress);
			}
		}
	}

	String prepareWriter(PdfWriter writer) throws DocumentException {

		// encrypt output?
		if (outputEncryptionStrength != EncryptionStrength.NONE || !outputOwnerPw.isEmpty()
				|| !outputUserPw.isEmpty()) {

			// if no strength is given, default to AES 128 bit,
			if (outputEncryptionStrength == EncryptionStrength.NONE) {
				outputEncryptionStrength = EncryptionStrength.AES128;
			}
			writer.setEncryption(outputUserPwPdfdoc, outputOwnerPwPdfdoc, outputUserPerms,
					outputEncryptionStrength.value);
		}

		return outputEncryptionStrength.pdfVersion;
	}

	void prepareWriter(PdfStamper stamper) throws DocumentException {
		if (outputEncryptionStrength != EncryptionStrength.NONE || !outputOwnerPw.isEmpty()
				|| !outputUserPw.isEmpty()) {
			if (outputEncryptionStrength == EncryptionStrength.NONE) {
				outputEncryptionStrength = EncryptionStrength.AES128;
			}
			stamper.setEncryption(outputUserPwPdfdoc, outputOwnerPwPdfdoc, outputUserPerms,
					outputEncryptionStrength.value);
		}
	}

	// Encodes an output PDF password. AES-256 uses raw UTF-8 bytes (which can
	// represent any character); the older handlers use PDFDocEncoding, in which
	// case a null return signals an unrepresentable character.
	static byte[] encodeOutputPassword(String pw, boolean utf8) {
		if (utf8) {
			return pw.getBytes(StandardCharsets.UTF_8);
		}
		return Passwords.utf8PasswordToPdfdoc(pw, true);
	}

	ErrorCode createOutput() throws DocumentException, IOException {
		if (!isValid())
			return ErrorCode.ERROR;

		/*
		 * bool rdfcat_available_b= false; { // is rdfcat available? first character should be a digit; // grab stderr
		 * to keep messages appearing to user; // 2>&1 might not work on older versions of Windows (e.g., 98); FILE* pp=
		 * popen( "rdfcat --version 2>&1", "r" ); if( pp ) { int cc= fgetc( pp ); if( '0'<= cc && cc<= '9' ) {
		 * rdfcat_available_b= true; } pclose( pp ); } }
		 */

		if (verboseReporting) {
			System.out.println();
			System.out.println("Creating Output ...");
		}

		if (outputOwnerPw.equals("PROMPT")) {
			outputOwnerPw = Pdftk.promptForPassword("owner", "the output PDF");
		}
		if (outputUserPw.equals("PROMPT")) {
			outputUserPw = Pdftk.promptForPassword("user", "the output PDF");
		}

		// AES-256 (PDF 2.0, security handler revision 6 / V5) expects UTF-8 encoded
		// passwords, unlike the older handlers which use PDFDocEncoding.
		boolean passwordUsesUtf8 = outputEncryptionStrength == EncryptionStrength.AES256;

		if (!outputOwnerPw.isEmpty()) {
			outputOwnerPwPdfdoc = encodeOutputPassword(outputOwnerPw, passwordUsesUtf8);
			if (outputOwnerPwPdfdoc == null) { // error
				System.err.println("Error: Owner password used to encrypt output PDF includes");
				System.err.println("   invalid characters.");
				return ErrorCode.ERROR;
			}
		}

		if (!outputUserPw.isEmpty()) {
			outputUserPwPdfdoc = encodeOutputPassword(outputUserPw, passwordUsesUtf8);
			if (outputUserPwPdfdoc == null) { // error
				System.err.println("Error: User password used to encrypt output PDF includes");
				System.err.println("   invalid characters.");
				return ErrorCode.ERROR;
			}
		}

		switch (operation) {
		case BURST:
		case DUMP_DATA_FIELDS:
		case DUMP_DATA_ANNOTS:
		case DUMP_DATA:
		case GENERATE_FDF:
		case UNPACK_FILES:
			// we should have been given only a single, input file
			if (1 < inputPdf.size()) { // error
				System.err.println("Error: Only one input PDF file may be used for the " + operation + " operation");
				return ErrorCode.ERROR;
			}
		default:
			break;
		}

		// NoClassDefFoundError / other unexpected Throwables are handled by the single
		// top-level catch-all in Pdftk.mainNoExit(), the only caller of createOutput().
		switch (operation) {
		case CAT:
		case SHUFFLE:
			Cat cat = new Cat(this);
			return cat.createOutputCat();
		case BURST:
			Burst burst = new Burst(this);
			return burst.createOutputBurst();
		case FILTER:
			Filter filter = new Filter(this);
			return filter.createOutputFilter();
		case DUMP_DATA_FIELDS:
		case DUMP_DATA_ANNOTS:
		case DUMP_DATA: { // report on input document
			PdfReader inputReader = inputPdf.get(0).readers.get(0).second;

			try {
				PrintStream ofs = Pdftk.getPrintStream(outputFilename, outputUtf8);
				try {
					if (operation == Keyword.DUMP_DATA) {
						Report.ReportOnPdf(ofs, inputReader, outputUtf8);
					} else if (operation == Keyword.DUMP_DATA_FIELDS) {
						Report.ReportAcroFormFields(ofs, inputReader, outputUtf8);
					} else if (operation == Keyword.DUMP_DATA_ANNOTS) {
						Report.ReportAnnots(ofs, inputReader, outputUtf8);
					}
				} finally {
					if (!outputFilename.isEmpty() && !outputFilename.equals("-")) {
						ofs.close();
					}
				}
			} catch (FileNotFoundException e) { // error
				System.err.println("Error: unable to open file for output: " + outputFilename);
				return ErrorCode.ERROR;
			}
		}
			break;

		case GENERATE_FDF: { // create a dummy FDF file that would work with the input PDF form
			PdfReader inputReader = inputPdf.get(0).readers.get(0).second;

			OutputStream ofs = Pdftk.getOutputStream(outputFilename, askAboutWarnings);
			if (ofs != null) {
				try {
					FdfWriter writer = new FdfWriter();
					AcroFields acroFields = inputReader.getAcroFields();
					// Export ALL fields including those with null V (unlike exportAsFdf which skips them)
					for (String name : acroFields.getAllFields().keySet()) {
						String value = acroFields.getField(name);
						if (value == null)
							value = "";
						int fieldType = acroFields.getFieldType(name);
						if (fieldType == AcroFields.FIELD_TYPE_TEXT || fieldType == AcroFields.FIELD_TYPE_LIST
								|| fieldType == AcroFields.FIELD_TYPE_COMBO) {
							writer.setFieldAsString(name, value);
						} else {
							writer.setFieldAsName(name, value);
						}
					}
					writer.writeTo(ofs);
				} finally {
					if (ofs != System.out) {
						ofs.close();
					}
				}
			} else { // error: getOutputStream() reports error
				return ErrorCode.ERROR;
			}
		}
			break;

		case UNPACK_FILES: { // copy PDF file attachments into current directory
			PdfReader inputReader = inputPdf.get(0).readers.get(0).second;
			Attachments attachments = new Attachments(this);
			attachments.unpackFiles(inputReader);
		}
			break;

		default:
			// error
			System.err.println("Unexpected pdftk Error in createOutput()");
			return ErrorCode.BUG;
		}

		return ErrorCode.NO_ERROR;
	}

	private enum ArgState {
		INPUT_FILES, INPUT_PW,

		PAGE_SEQ, FORM_DATA_FILENAME,

		ATTACH_FILE_FILENAME, ATTACH_FILE_PAGENUM, ATTACH_FILE_RELATION,

		UPDATE_INFO_FILENAME, UPDATE_XMP_FILENAME,

		OUTPUT, // state where we expect OUTPUT, next
		OUTPUT_FILENAME,

		OUTPUT_ARGS, // output args are order-independent; switch here
		OUTPUT_OWNER_PW, OUTPUT_USER_PW, OUTPUT_USER_PERMS,

		BACKGROUND_FILENAME, STAMP_FILENAME, REPLACEMENT_FONT_FILENAME,

		DONE
	};

	static class ArgStateMutable {
		ArgState value;
	}

	// convenience function; return true iff handled
	private boolean handleSomeOutputOptions(Keyword kw, ArgStateMutable argState) {
		switch (kw) {
		case OUTPUT:
			// added this case for the burst operation and "output" support;
			// also helps with backward compatibility of the "background" feature
			// change state
			argState.value = ArgState.OUTPUT_FILENAME;
			break;

		// state-altering keywords
		case OWNER_PW:
			// change state
			argState.value = ArgState.OUTPUT_OWNER_PW;
			break;
		case USER_PW:
			// change state
			argState.value = ArgState.OUTPUT_USER_PW;
			break;
		case USER_PERMS:
			// change state
			argState.value = ArgState.OUTPUT_USER_PERMS;
			break;

		////
		// no arguments to these keywords, so the state remains unchanged
		case ENCRYPT_40BIT:
			outputEncryptionStrength = EncryptionStrength.RC4_40;
			break;
		case ENCRYPT_128BIT:
			outputEncryptionStrength = EncryptionStrength.RC4_128;
			break;
		case ENCRYPT_AES128:
			outputEncryptionStrength = EncryptionStrength.AES128;
			break;
		case ENCRYPT_AES256:
			outputEncryptionStrength = EncryptionStrength.AES256;
			break;
		case FILT_UNCOMPRESS:
			outputUncompress = true;
			break;
		case FILT_COMPRESS:
			outputCompress = true;
			break;
		case FLATTEN:
			outputFlatten = true;
			break;
		case NEED_APPEARANCES:
			outputNeedAppearances = true;
			break;
		case DROP_XFA:
			outputDropXfa = true;
			break;
		case DROP_XMP:
			outputDropXmp = true;
			break;
		case KEEP_FIRST_ID:
			outputKeepFirstId = true;
			break;
		case KEEP_FINAL_ID:
			outputKeepFinalId = true;
			break;
		case VERBOSE:
			verboseReporting = true;
			break;
		case DONT_ASK:
			askAboutWarnings = false;
			break;
		case DO_ASK:
			askAboutWarnings = true;
			break;

		case BACKGROUND:
			if (operation != Keyword.FILTER) { // warning
				System.err.println("Warning: the \"background\" output option works only in filter mode.");
				System.err.println("  This means it won't work in combination with \"cat\", \"burst\",");
				System.err.println("  \"attach_file\", etc.  To run pdftk in filter mode, simply omit");
				System.err.println("  the operation, e.g.: pdftk in.pdf output out.pdf background back.pdf");
				System.err.println("  Or, use background as an operation; this is the preferred technique:");
				System.err.println("    pdftk in.pdf background back.pdf output out.pdf");
			}
			// change state
			argState.value = ArgState.BACKGROUND_FILENAME;
			break;

		case REPLACEMENT_FONT:
			argState.value = ArgState.REPLACEMENT_FONT_FILENAME;
			break;

		default: // not handled here; no change to *argState
			return false;
		}

		return true;
	}
}
