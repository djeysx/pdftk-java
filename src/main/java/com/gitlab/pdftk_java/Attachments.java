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

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PRStream;
import org.openpdf.text.pdf.PdfAnnotation;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfFileSpecification;
import org.openpdf.text.pdf.PdfIndirectReference;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNameTree;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;

class Attachments {

	TK_Session session;
	String outputFilename;
	ArrayList<String> inputAttachFileFilename;
	int inputAttachFilePagenum;
	String inputAttachFileRelation;
	boolean askAboutWarnings;

	Attachments(TK_Session session) {
		this.session = session;
		outputFilename = session.outputFilename;
		inputAttachFileFilename = session.inputAttachFileFilename;
		inputAttachFilePagenum = session.inputAttachFilePagenum;
		inputAttachFileRelation = session.inputAttachFileRelation;
		askAboutWarnings = session.askAboutWarnings;
	}

	static String dropPath(String ss) {
		int loc = ss.lastIndexOf(File.separatorChar);
		if (loc != -1 && loc != ss.length() - 1) {
			return ss.substring(loc + 1);
		}
		return ss;
	}

	static String normalizePathname(String outputPathname) {
		if (outputPathname.equals("PROMPT")) {
			outputPathname = Pdftk
					.promptForFilename("Please enter the directory where you want attachments unpacked:");
		}
		if (outputPathname.lastIndexOf(File.separatorChar) == outputPathname.length() - 1) {
			return outputPathname;
		} else { // add delim to end
			return outputPathname + File.separatorChar;
		}
	}

	static void unpackFile(PdfReader inputReader, PdfDictionary filespec, String outputPathname,
			boolean askAboutWarnings) {
		PdfObject type = inputReader.getPdfObject(filespec.get(PdfName.TYPE));
		if (type != null && (type.equals(PdfName.FILESPEC) || type.equals(PdfName.F))) {
			PdfObject ef = inputReader.getPdfObject(filespec.get(PdfName.EF));
			if (ef != null && ef.isDictionary()) {

				// UF introduced in PDF 1.7
				PdfObject fnObject = inputReader.getPdfObject(filespec.get(PdfName.UF));
				if (fnObject == null) { // try the F key
					fnObject = inputReader.getPdfObject(filespec.get(PdfName.F));
				}

				if (fnObject != null && fnObject.isString()) {

					// patch by Johann Felix Soden <johfel@gmx.de>
					// patch tweaked by Sid Steward:
					// toString() doesn't ensure conversion from internal encoding (e.g., Y+diaeresis)
					String fnStr = ((PdfString) fnObject).toUnicodeString();
					String fn = dropPath(fnStr);

					// did the user supply a path?
					if (!outputPathname.isEmpty()) { // prepend it
						fn = outputPathname + fn; // outputPathname has been normalized, already
					}

					// assuming that F key is used to store the data, and not DOS, Mac, or Unix
					PdfObject fileStream = inputReader.getPdfObject(((PdfDictionary) ef).get(PdfName.F));
					if (fileStream != null && fileStream.isStream()) {

						try {
							byte[] bytes = inputReader.getStreamBytes((PRStream) fileStream);
							OutputStream os = Pdftk.getOutputStreamFile(fn, askAboutWarnings, false);
							if (os != null) {
								try (os) {
									os.write(bytes);
								}
							}
						} catch (IOException e) {
							System.err.println("Error: failed to write attachment file: ");
							System.err.println("   " + fn);
							System.err.println("   Skipping.");
						}
					}
				}
			}
		}
	}

	void attachFiles(PdfReader inputReader, PdfWriter writer) throws IOException {
		if (!inputAttachFileFilename.isEmpty()) {

			if (inputAttachFilePagenum == -1) { // our signal to prompt the user for a pagenum
				System.out.println("Please enter the page number you want to attach these files to.");
				System.out.println("   The first page is 1.  The final page is \"end\".");
				System.out.println("   To attach files at the document level, just press Enter.");

				Scanner s = new Scanner(System.in);
				String buff = s.nextLine();
				if (buff.isEmpty()) { // attach to document
					inputAttachFilePagenum = 0;
				}
				if (buff.equals("end")) { // the final page
					inputAttachFilePagenum = inputReader.getNumberOfPages();
				} else {
					Pattern p = Pattern.compile("([0-9]*).*");
					Matcher m = p.matcher(buff);
					m.matches();
					try {
						inputAttachFilePagenum = Integer.parseInt(m.group(1));
					} catch (NumberFormatException e) {
						inputAttachFilePagenum = 0;
					}
				}
			} else if (inputAttachFilePagenum == -2) { // the final page ("end")
				inputAttachFilePagenum = inputReader.getNumberOfPages();
			}

			if (inputAttachFilePagenum != 0) { // attach to a page using annotations
				final int trans = 27;
				final int margin = 18;

				if (0 < inputAttachFilePagenum
						&& inputAttachFilePagenum <= inputReader.getNumberOfPages()) {

					PdfDictionary page = inputReader.getPageN(inputAttachFilePagenum);
					if (page != null && page.isDictionary()) {

						Rectangle cropBox = inputReader.getCropBox(inputAttachFilePagenum);
						float cornerTop = cropBox.getTop() - margin;
						float cornerLeft = cropBox.getLeft() + margin;

						PdfObject annotsObject = inputReader.getPdfObject(page.get(PdfName.ANNOTS));
						boolean annotsNew = false;
						if (annotsObject == null) { // create Annots array
							annotsObject = new PdfArray();
							annotsNew = true;
						}
						if (annotsObject.isArray()) {
							// grab cornerTop and cornerLeft from the bottom right of the newest annot
							PdfArray annots = (PdfArray) annotsObject;
							List<PdfObject> annotsArray = annots.getElements();
							for (PdfObject ii : annotsArray) {
								PdfObject annot = inputReader.getPdfObject(ii);
								if (annot != null && annot.isDictionary()) {
									PdfObject annotBbox = inputReader
											.getPdfObject(((PdfDictionary) annot).get(PdfName.RECT));
									if (annotBbox != null && annotBbox.isArray()) {
										List<PdfObject> bboxArray = ((PdfArray) annotBbox).getElements();
										if (bboxArray.size() == 4) {
											cornerTop = ((PdfNumber) bboxArray.get(1)).floatValue();
											cornerLeft = ((PdfNumber) bboxArray.get(2)).floatValue();
										}
									}
								}
							}
							for (String vit : inputAttachFileFilename) {
								if (vit.equals("PROMPT")) {
									vit = Pdftk.promptForFilename("Please enter a filename for attachment:");
								}

								String filename = dropPath(vit);

								// wrap our location over page bounds, if needed
								if (cropBox.getRight() < cornerLeft + trans) {
									cornerLeft = cropBox.getLeft() + margin;
								}
								if (cornerTop - trans < cropBox.getBottom()) {
									cornerTop = cropBox.getTop() - margin;
								}

								Rectangle annotBbox = new Rectangle(cornerLeft, cornerTop - trans,
										cornerLeft + trans, cornerTop);

								PdfAnnotation annot = PdfAnnotation.createFileAttachment(writer, annotBbox,
										filename, // contents
										null, vit, // the file path
										filename); // display name

								PdfIndirectReference ref = writer.addToBody(annot).getIndirectReference();

								annots.add(ref);

								// advance the location of our annotation
								cornerLeft += trans;
								cornerTop -= trans;
							}
							if (annotsNew) { // add new Annots array to page dict
								PdfIndirectReference ref = writer.addToBody(annots).getIndirectReference();
								page.put(PdfName.ANNOTS, ref);
							}
						}
					} else { // error
						System.err.println("Internal Error: unable to get page dictionary");
					}
				} else { // error
					System.err.print("Error: page number " + inputAttachFilePagenum);
					System.err.println(" is not present in the input PDF.");
				}
			} else { // attach to document using the EmbeddedFiles name tree
				PdfDictionary catalog = inputReader.getCatalog(); // to top, Root dict
				if (catalog != null && catalog.isDictionary()) {

					// the Names dict
					PdfObject namesObject = inputReader.getPdfObject(catalog.get(PdfName.NAMES));
					boolean namesNew = false;
					PdfObject afObject = inputReader.getPdfObject(catalog.get(new PdfName("AF")));
					boolean afNew = false;
					if (namesObject == null) { // create Names dict
						namesObject = new PdfDictionary();
						namesNew = true;
					}
					if (afObject == null) {
						afObject = new PdfArray();
						afNew = true;
					}
					if (namesObject != null && namesObject.isDictionary() && afObject != null && afObject.isArray()) {
						PdfDictionary names = (PdfDictionary) namesObject;
						PdfArray af = (PdfArray) afObject;

						// the EmbeddedFiles name tree (ref. 1.5, sec. 3.8.5), which is a dict at top
						PdfObject embFilesTree = inputReader.getPdfObject(names.get(PdfName.EMBEDDEDFILES));
						HashMap<String, PdfObject> embFilesMap = null;
						boolean embFilesTreeIsNew = false;
						if (embFilesTree != null) { // read current name tree of attachments into a map
							embFilesMap = PdfNameTree.readTree((PdfDictionary) embFilesTree);
						} else { // create material
							embFilesMap = new HashMap<String, PdfObject>();
							embFilesTreeIsNew = true;
						}

						////
						// add matter to name tree

						for (String vit : inputAttachFileFilename) {
							if (vit.equals("PROMPT")) {
								vit = Pdftk.promptForFilename("Please enter a filename for attachment:");
							}

							String filename = dropPath(vit);

							PdfFileSpecification filespec = null;
							try {
								// create the file spec. from file
								filespec = PdfFileSpecification.fileEmbedded(writer, vit, // the file path
										filename, // the display name
										null);
								filespec.put(new PdfName("AFRelationship"),
										new PdfName(inputAttachFileRelation));
							} catch (IOException ioe) { // file open error
								System.err.println("Error: Failed to open attachment file: ");
								System.err.println("   " + vit);
								System.err.println("   Skipping this file.");
								continue;
							}

							// add file spec. to PDF via indirect ref.
							PdfIndirectReference ref = writer.addToBody(filespec).getIndirectReference();

							// contruct a name, if necessary, to prevent possible key collision on the name tree
							String key = vit;
							for (int counter = 1; embFilesMap.containsKey(key); ++counter) { // append a unique
																									// suffix
								key = vit + "-" + counter;
							}

							// add file spec. to map
							embFilesMap.put(key, ref);
							af.add(ref);
						}

						if (!embFilesMap.isEmpty()) {
							// create a name tree from map
							PdfDictionary embFilesTreeNew = PdfNameTree.writeTree(embFilesMap, writer);

							if (embFilesTreeIsNew && embFilesTreeNew != null) {
								// adding new material
								PdfIndirectReference ref = writer.addToBody(embFilesTreeNew)
										.getIndirectReference();
								names.put(PdfName.EMBEDDEDFILES, ref);
							} else if (embFilesTree != null && embFilesTreeNew != null) {
								// supplementing old material
								((PdfDictionary) embFilesTree).merge(embFilesTreeNew);
							} else { // error
								System.err.println("Internal Error: no valid EmbeddedFiles tree to add to PDF.");
							}

							if (namesNew) {
								// perform addToBody only after packing new names into names;
								// use the resulting ref. to pack our new Names dict. into the catalog (Root)
								PdfIndirectReference ref = writer.addToBody(names).getIndirectReference();
								catalog.put(PdfName.NAMES, ref);
							}
							if (afNew) {
								catalog.put(new PdfName("AF"), af);
							}
						}
					} else { // error
						System.err.println("Internal Error: couldn't read or create PDF Names dictionary.");
					}
				} else { // error
					System.err.println("Internal Error: couldn't read input PDF Root dictionary.");
					System.err.println("   File attachment failed; no new files attached to output.");
				}
			}
		}
	}

	void unpackFiles(PdfReader inputReader) {
		// output pathname; PROMPT if necessary
		String outputPathname = normalizePathname(outputFilename);

		{ // unpack document attachments
			PdfDictionary catalog = inputReader.getCatalog(); // to top, Root dict
			if (catalog != null && catalog.isDictionary()) {

				// the Names dict
				PdfObject names = inputReader.getPdfObject(catalog.get(PdfName.NAMES));
				if (names != null && names.isDictionary()) {

					// the EmbeddedFiles name tree (ref. 1.5, sec. 3.8.5), which is a dict at top
					PdfObject embFilesTree = inputReader
							.getPdfObject(((PdfDictionary) names).get(PdfName.EMBEDDEDFILES));
					HashMap<String, PdfObject> embFilesMap = null;
					if (embFilesTree != null && embFilesTree.isDictionary()) {
						// read current name tree of attachments into a map
						embFilesMap = PdfNameTree.readTree((PdfDictionary) embFilesTree);

						for (PdfObject value : embFilesMap.values()) {
							PdfObject filespec = inputReader.getPdfObject(value);
							if (filespec != null && filespec.isDictionary()) {

								unpackFile(inputReader, (PdfDictionary) filespec, outputPathname,
										askAboutWarnings);
							}
						}
					}
				}
			}
		}

		{ // unpack page attachments
			int numPages = inputReader.getNumberOfPages();
			for (int ii = 1; ii <= numPages; ++ii) { // 1-based page ref.s

				PdfDictionary page = inputReader.getPageN(ii);
				if (page != null && page.isDictionary()) {

					PdfObject annots = inputReader.getPdfObject(page.get(PdfName.ANNOTS));
					if (annots != null && annots.isArray()) {

						List<PdfObject> annotsArray = ((PdfArray) annots).getElements();
						for (PdfObject jj : annotsArray) {
							PdfObject annotObject = inputReader.getPdfObject(jj);
							if (annotObject != null && annotObject.isDictionary()) {
								PdfDictionary annot = (PdfDictionary) annotObject;

								PdfObject subtype = inputReader.getPdfObject(annot.get(PdfName.SUBTYPE));
								if (subtype != null && subtype.equals(PdfName.FILEATTACHMENT)) {

									PdfObject filespec = inputReader.getPdfObject(annot.get(PdfName.FS));
									if (filespec != null && filespec.isDictionary()) {

										unpackFile(inputReader, (PdfDictionary) filespec, outputPathname,
												askAboutWarnings);
									}
								}
							}
						}
					}
				}
			}
		}
	}
}
