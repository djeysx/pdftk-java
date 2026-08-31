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
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Properties;
import java.util.Scanner;

public class Pdftk {

	static final String PDFTK_VER = loadVersion();

	private static String loadVersion() {
		try (InputStream is = Pdftk.class
				.getResourceAsStream("/META-INF/maven/com.gitlab.djeysx/pdftk-java/pom.properties")) {
			if (is != null) {
				Properties props = new Properties();
				props.load(is);
				String version = props.getProperty("version");
				if (version != null)
					return version;
			}
		} catch (IOException ignored) {
		}
		return "unknown";
	}

	static final boolean ASK_ABOUT_WARNINGS = false;

	static {
		System.setProperty("java.awt.headless", "true");
	}

	static String promptForPassword(String passName, String passApp) {
		System.out.println("Please enter the " + passName + " password to use on " + passApp + ".");
		System.out.println("   It can be empty, or have a maximum of 32 characters:");
		// System.in is process-wide and outlives this call; never close a Scanner wrapping it.
		@SuppressWarnings("resource")
		Scanner s = new Scanner(System.in);
		String password = s.nextLine();
		if (32 < password.length()) { // too long; trim
			System.out.println("The password you entered was over 32 characters long,");
			System.out.println("   so I am dropping: \"" + password.substring(32) + "\"");
			password = password.substring(0, 32);
		}
		return password;
	}

	static boolean firstWarnArgIsPawword = true;
	static void warnIfArgumentIsPassword(String password) {
		if (firstWarnArgIsPawword && !password.isEmpty() && !password.equals("PROMPT")) {
			firstWarnArgIsPawword = false;
			System.err.println("Warning: Using a password on the command line interface can be insecure.");
			System.err.println("Use the keyword PROMPT to supply a password via standard input instead.");
		}
	}

	static String promptForFilename(String message) {
		// input could be multibyte, so try working
		// with bytes instead of formatted input features

		System.out.println(message);

		@SuppressWarnings("resource")
		Scanner s = new Scanner(System.in);
		return s.nextLine();
	}

	static boolean confirmOverwrite(String filename) {
		System.out.println("Warning: the output file: " + filename + " already exists.  Overwrite? (y/n)");
		@SuppressWarnings("resource")
		Scanner s = new Scanner(System.in);
		String buff = s.nextLine();
		return buff.startsWith("y") || buff.startsWith("Y");
	}

	static OutputStream getOutputStream(String outputFilename, boolean askAboutWarnings) {
		if (outputFilename.isEmpty() || outputFilename.equals("PROMPT")) {
			outputFilename = promptForFilename("Please enter a name for the output:");
			// recurse; try again
			return getOutputStream(outputFilename, askAboutWarnings);
		}
		if (outputFilename.equals("-")) { // stdout
			return System.out;
		}

		return getOutputStreamFile(outputFilename, askAboutWarnings, true);
	}

	static OutputStream getOutputStreamFile(String outputFilename, boolean checkOverwrite, boolean required) {
		try {
			Path p = FileSystems.getDefault().getPath(outputFilename);
			if (checkOverwrite) {
				return Files.newOutputStream(p, StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW);
			} else {
				return Files.newOutputStream(p);
			}
		} catch (FileAlreadyExistsException e) {
			if (!confirmOverwrite(outputFilename)) {
				if (required) {
					return getOutputStream("PROMPT", checkOverwrite);
				} else {
					System.err.println("   Skipping: " + outputFilename);
				}
			}
		} catch (IOException | InvalidPathException e) {
			System.err.println("Error: Failed to open output file: ");
			System.err.println("   " + outputFilename);
			if (required) {
				System.err.println("   No output created.");
			} else {
				System.err.println("   Skipping.");
			}
		}
		return null;
	}

	static PrintStream getPrintStream(String outputFilename, boolean outputUtf8) throws IOException {
		Charset encoding = (outputUtf8 ? StandardCharsets.UTF_8 : StandardCharsets.US_ASCII);
		if (outputFilename.isEmpty() || outputFilename.equals("-")) {
			return new PrintStream(System.out, true, encoding.name());
		} else {
			return new PrintStream(outputFilename, encoding.name());
		}
	}

	public static void main(String[] args) {
		System.exit(mainNoExit(args));
	}

	public static int mainNoExit(String[] args) {
		boolean help = false;
		boolean version = false;
		boolean synopsis = (args.length == 0);
		ErrorCode retVal = ErrorCode.NO_ERROR; // default: no error

		for (String argv : args) {
			version = version || (argv.equals("--version")) || (argv.equals("-version"));
			help = help || (argv.equals("--help")) || (argv.equals("-help")) || (argv.equals("-h"));
		}

		if (help) {
			describeFull();
		} else if (version) {
			describeHeader();
		} else if (synopsis) {
			describeSynopsis();
		} else {
			try {
				TK_Session session = new TK_Session();
				session.parse(args);

				session.dumpSessionData();

				if (session.isValid()) {
					// createOutput() prints necessary error messages
					retVal = session.createOutput();
					if (retVal == ErrorCode.ERROR) {
						System.err.println("   No output created.");
					} else if (retVal == ErrorCode.PARTIAL) {
						System.err.println("   Not all outputs created.");
						retVal = ErrorCode.ERROR;
					}
				} else { // error
					System.err.println("Done.  Input errors, so no output created.");
					retVal = ErrorCode.ERROR;
				}
			}
			// A ClassCastException here usually means one input PDF has an object of the
			// wrong type somewhere (e.g. a direct object where an indirect reference is
			// expected) -- i.e. it doesn't conform to the PDF standard.
			catch (java.lang.ClassCastException classCastException) {
				System.err.println("Error: One input PDF seems to not conform to the PDF standard.");
				System.err.println("Please report this bug to the program which produced the PDF.");
				System.err.println();
				System.err.println("Java Exception:");
				classCastException.printStackTrace();
				retVal = ErrorCode.ERROR;
			} catch (NoClassDefFoundError error) {
				describeMissingLibrary(error);
				retVal = ErrorCode.ERROR;
			} catch (java.lang.Throwable throwable) {
				System.err.println("Unhandled Java Exception in main():");
				throwable.printStackTrace();
				retVal = ErrorCode.BUG;
			}
		}
		if (retVal == ErrorCode.BUG) {
			describeBugReport();
		}
		return retVal.code;
	}

	static void describeHeader() {
		System.out.println("pdftk port to java " + PDFTK_VER + " a Handy Tool for Manipulating PDF Documents");
		System.out.println("Copyright (c) 2026 Jerome Genetay - https://gitlab.com/djeysx/pdftk-java");
		System.out.println("Copyright (c) 2017-2023 Marc Vinyals - https://gitlab.com/pdftk-java/pdftk");
		System.out.println("Copyright (c) 2003-2013 Steward and Lee, LLC.");
		System.out.println("Copyright (c) 1999-2009 Bruno Lowagie, Paulo Soares, et al.");
		System.out.println("This fork of pdftk-java uses OpenPDF, which is a fork of iText.");
		System.out.println("This is free software; see the source code for copying conditions. There is");
		System.out.println("NO warranty, not even for MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.");
	}

	static void describeResource(String resource) {
		try (InputStream inputStream = Pdftk.class.getResourceAsStream("/" + resource)) {
			inputStream.transferTo(System.out);
		} catch (IOException e) {
			e.printStackTrace();
			describeBugReport();
		}
	}

	static void describeSynopsis() {
		describeResource("resources/synopsis.txt");
	}

	static void describeFull() {
		describeHeader();
		System.out.println();

		describeSynopsis();
		System.out.println();

		describeResource("resources/description.txt");
	}

	static void describeBugReport() {
		System.err.println("There was a problem with pdftk-java. Please report it at");
		System.err.println("https://gitlab.com/pdftk-java/pdftk/issues");
		System.err.println("including the message above, the version of pdftk-java (" + PDFTK_VER
				+ "), and if possible steps to reproduce the error.");
	}

	static void describeMissingLibrary(Throwable error) {
		System.err.println("Error: could not load a required library for this operation.");
		System.err.println(error);
		System.err.println("Make sure that bcprov and commons-lang3 are installed and included in the");
		System.err.println("classpath. See also https://gitlab.com/pdftk-java/pdftk/issues/2.");
	}
}
