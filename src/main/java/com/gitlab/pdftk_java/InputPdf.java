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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;

import org.openpdf.text.exceptions.BadPasswordException;
import org.openpdf.text.exceptions.InvalidPdfException;
import org.openpdf.text.pdf.PdfReader;

class InputPdf {
	String filename = "";
	String password = "";
	boolean authorized = true;
	byte[] buffer = null; // Copy input to memory if reading from stdin.

	String role = "input";
	String roleDetermined = "an input";

	// keep track of which pages get output under which readers,
	// because one reader mayn't output the same page twice;
	static class PagesReader {
		HashSet<Integer> first = new HashSet<Integer>();
		PdfReader second;

		PagesReader(PdfReader second) {
			this.second = second;
		}
	}

	ArrayList<PagesReader> readers = new ArrayList<PagesReader>();

	int numPages = 0;

	InputPdf.PagesReader addReader(boolean keepArtifacts, boolean askAboutWarnings) {
		boolean openSuccess = true;
		InputPdf.PagesReader pr = null;

		// No point on asking for a password after we read all of stdin.
		if (filename.equals("-"))
			askAboutWarnings = false;

		try {
			PdfReader reader = null;
			if (filename.equals("PROMPT")) {
				filename = Pdftk.promptForFilename("Please enter a filename for " + roleDetermined + " PDF:");
			}
			if (password.isEmpty()) {
				if (filename.equals("-")) {
					if (buffer == null)
						buffer = System.in.readAllBytes();
					reader = new PdfReader(buffer);
				} else {
					reader = new PdfReader(filename);
				}
			} else {
				if (password.equals("PROMPT")) {
					password = Pdftk.promptForPassword("open", "the " + role + " PDF:\n   " + filename);
				}

				byte[] passwordBytes = Passwords.utf8PasswordToPdfdoc(password, false); // allow user to enter
																								// greatest selection
																								// of chars

				if (passwordBytes != null) {
					if (filename.equals("-")) {
						if (buffer == null)
							buffer = System.in.readAllBytes();
						reader = openReader(buffer, null, passwordBytes);
					} else {
						reader = openReader(null, filename, passwordBytes);
					}
				} else { // bad password
					System.err.println("Error: Password used to decrypt " + role + " PDF:");
					System.err.println("   " + filename);
					System.err.println("   includes invalid characters.");
					return null; // <--- return
				}
			}

//			if (reader == null) {
//				System.err.println("Error: Unexpected null from open_reader()");
//				return null; // <--- return
//			}

			if (!keepArtifacts) {
				// generally useful operations
				reader.consolidateNamedDestinations();
				reader.removeUnusedObjects();
				// reader->shuffleSubsetNames(); // changes the PDF subset names, but not the PostScript
				// font names
			}

			numPages = reader.getNumberOfPages();

			// keep tally of which pages have been laid claim to in this reader;
			// when creating the final PDF, this tally will be decremented
			pr = new InputPdf.PagesReader(reader);
			readers.add(pr);

			authorized = true; // instead of: ( !reader->encrypted || reader->ownerPasswordUsed );

			if (openSuccess && reader.isEncrypted() && !reader.isOwnerPasswordUsed()) {
				System.err.println("WARNING: The creator of the " + role + " PDF:");
				System.err.println("   " + filename);
				System.err.println("   has set an owner password (which is not required to handle this PDF).");
				System.err.println("   You did not supply this password. Please respect any copyright.");
			}

			if (!authorized) {
				openSuccess = false;
			}
		} catch (BadPasswordException bpe) {
			authorized = false;
			openSuccess = false;
		} catch (InvalidPdfException ipe) {
			System.err.println("Error: Invalid PDF: " + ipe.getMessage());
			openSuccess = false;
		} catch (IOException ioe) { // file open error
			// OpenPDF has no dedicated exception type for a missing file: it reports it as
			// a plain IOException whose message contains this substring
			// (org.openpdf.text.pdf.RandomAccessFileOrArray).
			String message = ioe.getMessage();
			if (message != null && message.indexOf("not found as file or resource") != -1) {
				System.err.println("Error: Unable to find file.");
			} else { // unexpected error
				System.err.println("Error: Unexpected Exception in open_reader()");
				ioe.printStackTrace(); // debug
			}
			openSuccess = false;
		} catch (StackOverflowError e) { // malformed PDF with circular references
			openSuccess = false;
			System.err.println("Error: Failed to read PDF (possibly circular page tree): " + filename);
		}

		if (!authorized && askAboutWarnings) {
			// prompt for a new password
			if (password.isEmpty()) {
				System.err.println("The password for the " + role + " PDF:");
				System.err.println("   " + filename);
				System.err.println("   is missing.  This PDF is encrypted, and you must supply the");
				System.err.println("   owner or the user password to open it. To quit, enter a blank");
				System.err.println("   password at the next prompt.");
			} else {
				System.err.println("The password you supplied for the " + role + " PDF:");
				System.err.println("   " + filename);
				System.err.println("   did not work.  This PDF is encrypted, and you must supply the");
				System.err.println("   owner or the user password to open it. To quit, enter a blank");
				System.err.println("   password at the next prompt.");
			}

			password = Pdftk.promptForPassword("open", "the " + role + " PDF:\n   " + filename);
			if (!password.isEmpty()) { // reset flags try again
				authorized = true;
				return (addReader(keepArtifacts, askAboutWarnings)); // <--- recurse, return
			}
		}

		// report
		if (!openSuccess) { // file open error
			System.err.println("Error: Failed to open " + role + " PDF file: ");
			System.err.println("   " + filename);
			if (!authorized) {
				if (password.isEmpty()) {
					System.err.println("   OWNER OR USER PASSWORD REQUIRED, but not given");
				} else {
					System.err.println("   OWNER OR USER PASSWORD REQUIRED, but incorrect");
				}
			}
		}

		return openSuccess ? pr : null;
	}

	// Opens a PdfReader from either a byte buffer or a filename (exactly one is
	// non-null). If the PDFDocEncoding password bytes are rejected, retries once
	// with the UTF-8 encoding required by AES-256 (PDF 2.0, security handler
	// revision 6). For an ASCII password both encodings are identical.
	private PdfReader openReader(byte[] buffer, String path, byte[] passwordBytes) throws IOException {
		try {
			return buffer != null ? new PdfReader(buffer, passwordBytes) : new PdfReader(path, passwordBytes);
		} catch (BadPasswordException bpe) {
			byte[] utf8Bytes = password.getBytes(StandardCharsets.UTF_8);
			if (Arrays.equals(utf8Bytes, passwordBytes)) {
				throw bpe;
			}
			return buffer != null ? new PdfReader(buffer, utf8Bytes) : new PdfReader(path, utf8Bytes);
		}
	}
}
