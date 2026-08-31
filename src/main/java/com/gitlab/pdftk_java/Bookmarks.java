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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.ListIterator;

import org.openpdf.text.pdf.PRIndirectReference;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfDestination;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfIndirectReference;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfNumber;
import org.openpdf.text.pdf.PdfObject;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfString;
import org.openpdf.text.pdf.PdfWriter;

class Bookmarks {

	static int GetPageNumber(PdfDictionary dict, PdfReader reader, HashMap<PdfDictionary, Integer> cache) {
		// take a PdfPage dictionary and return its page location in the document;
		// recurse our way up the pages tree, counting pages as we go;
		// dict may be a page or a page tree object;
		// return value is zero-based;
		{ // consult the cache
			Integer it = cache.get(dict);
			if (it != null)
				return it;
		}

		int retVal = 0;

		if (dict != null && dict.contains(PdfName.PARENT)) {
			PdfObject parentObject = PdfReader.getPdfObject(dict.get(PdfName.PARENT));
			if (parentObject != null && parentObject.isDictionary()) {
				PdfDictionary parent = (PdfDictionary) parentObject;
				// a parent is a page tree object and will have Kids

				// recurse up the page tree
				int sumPages = GetPageNumber(parent, reader, cache);

				PdfObject parentKids = PdfReader.getPdfObject(parent.get(PdfName.KIDS));
				if (parentKids != null && parentKids.isArray()) {
					// Kids may be Pages or Page Tree Nodes

					// iterate over *dict's parent's kids until we run into *dict
					List<PdfObject> kids = ((PdfArray) parentKids).getElements();
					if (kids != null) {
						for (PdfObject kidRef : kids) {

							PdfObject kidObject = PdfReader.getPdfObject(kidRef);
							if (kidObject != null && kidObject.isDictionary()) {
								PdfDictionary kid = (PdfDictionary) kidObject;

								// Translator note: comparing references
								if (kid == dict) { // we have what we were looking for
									retVal = sumPages;
								}

								// is kid a page, or is kid a page tree object? add count to sum;
								// PdfDictionary::isPage() and PdfDictionary::isPages()
								// are not reliable, here

								PdfObject kidType = PdfReader.getPdfObject(kid.get(PdfName.TYPE));
								if (kidType != null && kidType.isName()) {

									if (kidType.equals(PdfName.PAGE)) {
										// *kid is a Page

										// store page number in our cache
										cache.put(kid, sumPages);

										//
										sumPages += 1;
									} else if (kidType.equals(PdfName.PAGES)) {
										// *kid is a Page Tree Node

										PdfObject count = PdfReader.getPdfObject(kid.get(PdfName.COUNT));
										if (count != null && count.isNumber()) {

											//
											sumPages += ((PdfNumber) count).intValue();
										} else { // error
											System.err.println("pdftk Error in GetPageNumber(): invalid count;");
										}
									} else { // error
										System.err.println("pdftk Error in GetPageNumber(): unexpected kid type;");
									}
								} else { // error
									System.err.println("pdftk Error in GetPageNumber(): invalid kidType;");
								}
							} else { // error
								System.err.println("pdftk Error in GetPageNumber(): invalid kid;");
							}
						} // done iterating over kids

					} else { // error
						System.err.println("pdftk Error in GetPageNumber(): invalid kids;");
					}
				} else { // error
					System.err.println("pdftk Error in GetPageNumber(): invalid kids array;");
				}
			} else { // error
				System.err.println("pdftk Error in GetPageNumber(): invalid parent;");
			}
		} else {
			// *dict has no parent; end recursion
			retVal = 0;
			cache.put(dict, retVal);
		}

		return retVal;
	}

	static int ReadOutlines(ArrayList<PdfBookmark> bookmarkData, PdfDictionary outline, int level,
			PdfReader reader, boolean utf8) {

		int retVal = 0;
		HashMap<PdfDictionary, Integer> cache = new HashMap<PdfDictionary, Integer>();

		while (outline != null) {

			// load this with collected data, then add to vector
			PdfBookmark bookmark = new PdfBookmark();

			// the title
			PdfObject title = PdfReader.getPdfObject(outline.get(PdfName.TITLE));
			if (title != null && title.isString()) {
				bookmark.title = Report.OutputPdfString((PdfString) title, utf8);
			} else { // error
				retVal = 1;
			}

			// the level; 1-based to jive with HTML heading level concept
			bookmark.level = level + 1;

			// page number, 1-based;
			// a zero value indicates no page destination or an error
			{
				boolean failed = false;

				// the destination object may take be in a couple different places
				// and may take a couple, different forms

				PdfObject destination = null;
				{
					if (outline.contains(PdfName.DEST)) {
						destination = PdfReader.getPdfObject(outline.get(PdfName.DEST));
					} else if (outline.contains(PdfName.A)) {

						PdfObject actionObject = PdfReader.getPdfObject(outline.get(PdfName.A));
						if (actionObject != null && actionObject.isDictionary()) {
							PdfDictionary action = (PdfDictionary) actionObject;

							PdfObject actionSubtype = PdfReader.getPdfObject(action.get(PdfName.S));
							if (actionSubtype != null && actionSubtype.isName()) {

								if (actionSubtype.equals(PdfName.GOTO)) {
									destination = PdfReader.getPdfObject(action.get(PdfName.D));
								} else { // immediate action is not a link in this document;
									// not an error
									// failed= true;
								}
							} else { // error
								failed = true;
							}
						} else { // error
							failed = true;
						}
					} else { // unexpected
						failed = true;
					}
				}

				// destination is an array
				// Named destinations handled by PdfReader::consolidateNamedDestinations
				if (destination != null && destination.isArray()) {

					List<PdfObject> arrayList = ((PdfArray) destination).getElements();
					if (arrayList != null && !arrayList.isEmpty()) {

						PdfObject page = PdfReader.getPdfObject(arrayList.get(0));
						if (page != null && page.isDictionary()) {
							bookmark.pageNum = GetPageNumber((PdfDictionary) page, reader, cache) + 1;
						} else if (page != null && page.isNumber()) {
							// page should always be a PdfDictionary (cf PDF Reference 1.7 Section 12.3.2.2)
							// but seen PdfNumber in the wild (cf pdftk-java issue 123)
							bookmark.pageNum = ((PdfNumber) page).intValue() + 1;
						} else { // error
							failed = true;
						}
					} else { // error
						failed = true;
					}
				} else { // error
					failed = true;
				}

				if (failed) { // output our 'null page reference' code
					bookmark.pageNum = 0;
				}
			}

			// add bookmark to collected data
			if (0 < bookmark.level)
				bookmarkData.add(bookmark);

			// recurse into any children
			if (outline.contains(PdfName.FIRST)) {
				PdfObject child = PdfReader.getPdfObject(outline.get(PdfName.FIRST));
				if (child.isDictionary()) {
					retVal += ReadOutlines(bookmarkData, (PdfDictionary) child, level + 1, reader, utf8);
				}
			}

			// iterate over siblings
			if (outline.contains(PdfName.NEXT)) {
				PdfObject sibling = PdfReader.getPdfObject(outline.get(PdfName.NEXT));
				if (sibling.isDictionary()) {
					outline = (PdfDictionary) sibling;
				} else // break out of loop
					outline = null;
			} else // break out of loop
				outline = null;
		}

		return retVal;
	}

	static void RemoveBookmarks(PdfReader reader, PdfDictionary bookmark) {
		// call reader->removeUnusedObjects() afterward
		if (bookmark.contains(PdfName.FIRST)) { // recurse
			PdfObject first = PdfReader.getPdfObject(bookmark.get(PdfName.FIRST));
			if (first.isDictionary()) {
				RemoveBookmarks(reader, (PdfDictionary) first);
			}
			bookmark.remove(PdfName.FIRST);
		}

		if (bookmark.contains(PdfName.NEXT)) { // recurse
			PdfObject next = PdfReader.getPdfObject(bookmark.get(PdfName.NEXT));
			if (next.isDictionary()) {
				RemoveBookmarks(reader, (PdfDictionary) next);
			}
			bookmark.remove(PdfName.NEXT);
		}

		bookmark.remove(PdfName.PARENT);
		bookmark.remove(PdfName.PREV);
		bookmark.remove(PdfName.LAST);
	}

	static class BuildBookmarksState {
		PdfDictionary finalChild;
		PdfIndirectReference finalChildRef;
		int numBookmarksTotal;
	}

	// Translator note: returns numBookmarksTotal
	static int BuildBookmarks(PdfReader reader, ListIterator<PdfBookmark> it, PdfDictionary parent,
			PRIndirectReference parentRef, int parentLevel, boolean utf8) {
		int numBookmarksTotal = 0;

		PdfDictionary bookmarkPrev = null;
		PRIndirectReference bookmarkFirstRef = null;
		PRIndirectReference bookmarkPrevRef = null;
		int numBookmarks = 0;

		PdfBookmark itContent = it.next();
		it.previous();
		if (parentLevel + 1 < itContent.level) { // first child jumping levels

			////
			// add missing level

			++numBookmarks;
			++numBookmarksTotal;
			PdfDictionary bookmark = new PdfDictionary();
			PRIndirectReference bookmarkRef = reader.addPdfObject(bookmark);
			bookmarkFirstRef = bookmarkRef;

			bookmark.put(PdfName.PARENT, (PdfObject) parentRef);

			PdfString title = new PdfString("");
			bookmark.put(PdfName.TITLE, title);

			bookmarkPrev = bookmark;
			bookmarkPrevRef = bookmarkRef;

			// recurse in loop
		}

		for (; it.hasNext(); it.next()) {
			itContent = it.next();
			it.previous();

			if (parentLevel + 1 < itContent.level) { // encountered child; recurse
				numBookmarksTotal += BuildBookmarks(reader, it, bookmarkPrev, // parent
						bookmarkPrevRef, parentLevel + 1, utf8);
				it.previous();
				continue;
			} else if (itContent.level < parentLevel + 1) {
				break; // no more children; add children to parent and return
			}

			////
			// create child

			++numBookmarks;
			++numBookmarksTotal;
			PdfDictionary bookmark = new PdfDictionary();
			PRIndirectReference bookmarkRef = reader.addPdfObject(bookmark);
			if (bookmarkFirstRef == null)
				bookmarkFirstRef = bookmarkRef;

			bookmark.put(PdfName.PARENT, (PdfObject) parentRef);

			if (bookmarkPrevRef != null) {
				bookmark.put(PdfName.PREV, (PdfObject) bookmarkPrevRef);
				bookmarkPrev.put(PdfName.NEXT, (PdfObject) bookmarkRef);
			}

			if (utf8) { // UTF-8 encoded input
				bookmark.put(PdfName.TITLE, new PdfString(itContent.title /*
																				 * , itext::PdfObject::TEXT_UNICODE
																				 */));
			} else { // XML entities input
				String jvs = DataImport.XmlStringToJcharArray(itContent.title);

				bookmark.put(PdfName.TITLE, new PdfString(jvs /*
																 * , itext::PdfObject::TEXT_UNICODE
																 */));
			}

			if (0 < itContent.pageNum) { // destination
				PdfDestination dest = new PdfDestination(PdfDestination.FIT);
				PRIndirectReference pageRef = reader.getPageOrigRef(itContent.pageNum);
				if (pageRef != null) {
					dest.addPage((PdfIndirectReference) pageRef);
				}
				bookmark.put(PdfName.DEST, dest);
			}

			bookmarkPrev = bookmark;
			bookmarkPrevRef = bookmarkRef;
		}

		if (bookmarkFirstRef != null && bookmarkPrevRef != null) {
			// pack these children into parent before returning
			parent.put(PdfName.FIRST, (PdfObject) bookmarkFirstRef);
			parent.put(PdfName.LAST, (PdfObject) bookmarkPrevRef);
			if (parentLevel == 0) {
				parent.put(PdfName.COUNT, new PdfNumber(numBookmarksTotal));
			} else {
				parent.put(PdfName.COUNT, new PdfNumber(numBookmarks));
			}
		}

		return numBookmarksTotal;
	}

	// for use with writers, e.g. PdfCopy (esp. PdfCopy.setOutlines())
	static void BuildBookmarks(PdfWriter writer, ListIterator<PdfBookmark> it, PdfDictionary parent,
			PdfIndirectReference parentRef, PdfDictionary afterChild, PdfIndirectReference afterChildRef,
			int parentLevel, int pageNumOffset, int levelOffset, boolean utf8, BuildBookmarksState state)
			throws IOException {
		// when using afterChild, caller must
		// call writer->addToBody( afterChild, afterChildRef ) upon return
		PdfDictionary bookmarkPrev = afterChild;
		PdfIndirectReference bookmarkPrevRef = afterChildRef;

		PdfIndirectReference bookmarkFirstRef = null;
		int numBookmarks = 0;

		PdfBookmark itContent = it.next();
		it.previous();
		if (parentLevel + 1 < itContent.level) { // first child jumping levels

			////
			// add missing level

			++numBookmarks;
			++state.numBookmarksTotal;
			PdfDictionary bookmark = new PdfDictionary();
			PdfIndirectReference bookmarkRef = writer.getPdfIndirectReference();
			bookmarkFirstRef = bookmarkRef;

			bookmark.put(PdfName.PARENT, (PdfObject) parentRef);

			PdfString title = new PdfString("");
			bookmark.put(PdfName.TITLE, title);

			bookmarkPrev = bookmark;
			bookmarkPrevRef = bookmarkRef;

			// recurse in loop
		}

		for (; it.hasNext(); it.next()) {
			itContent = it.next();
			it.previous();

			if (parentLevel + 1 < itContent.level) { // encountered child; recurse
				BuildBookmarks(writer, it, bookmarkPrev, // parent
						bookmarkPrevRef, null, null, parentLevel + 1, pageNumOffset, levelOffset, utf8,
						state);
				it.previous();
				continue;
			} else if (itContent.level < parentLevel + 1) {
				break; // no more children; add children to parent and return
			}

			////
			// create child

			++numBookmarks;
			++state.numBookmarksTotal;
			PdfDictionary bookmark = new PdfDictionary();
			PdfIndirectReference bookmarkRef = writer.getPdfIndirectReference();
			if (bookmarkFirstRef == null)
				bookmarkFirstRef = bookmarkRef;

			bookmark.put(PdfName.PARENT, (PdfObject) parentRef);

			if (bookmarkPrevRef != null) {
				bookmark.put(PdfName.PREV, (PdfObject) bookmarkPrevRef);
				bookmarkPrev.put(PdfName.NEXT, (PdfObject) bookmarkRef);
			}

			if (utf8) { // UTF-8 encoded input
				bookmark.put(PdfName.TITLE, new PdfString(itContent.title /*
																				 * , itext::PdfObject::TEXT_UNICODE
																				 */));
			} else { // XML entities input
				String jvs = DataImport.XmlStringToJcharArray(itContent.title);

				bookmark.put(PdfName.TITLE, new PdfString(jvs /*
																 * , itext::PdfObject::TEXT_UNICODE
																 */));
			}

			if (0 < itContent.pageNum) { // destination
				PdfDestination dest = new PdfDestination(PdfDestination.FIT);
				PdfIndirectReference pageRef = writer.getPageReference(itContent.pageNum + pageNumOffset);
				if (pageRef != null) {
					dest.addPage((PdfIndirectReference) pageRef);
				}
				bookmark.put(PdfName.DEST, dest);
			}

			// finished with prev; add to body
			if (bookmarkPrev != null)
				writer.addToBody(bookmarkPrev, bookmarkPrevRef);

			bookmarkPrev = bookmark;
			bookmarkPrevRef = bookmarkRef;
		}

		// finished with prev; add to body (unless we're appending)
		if (bookmarkPrev != null && afterChild == null)
			writer.addToBody(bookmarkPrev, bookmarkPrevRef);

		if (bookmarkFirstRef != null && bookmarkPrevRef != null) {
			// pack these children into parent before returning
			if (!parent.contains(PdfName.FIRST)) // in case we're appending
				parent.put(PdfName.FIRST, (PdfObject) bookmarkFirstRef);
			parent.put(PdfName.LAST, (PdfObject) bookmarkPrevRef);
			if (parentLevel == 0) { // only for top-level "outlines" dict
				parent.put(PdfName.COUNT, new PdfNumber(state.numBookmarksTotal));
			} else {
				parent.put(PdfName.COUNT, new PdfNumber(numBookmarks));
			}
		}

		// pass back to calling function so it can call BuildBookmarks serially
		state.finalChild = bookmarkPrev;
		state.finalChildRef = bookmarkPrevRef;
	}
}
