package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class CatTest extends BlackBox {
	@Test
	public void cat() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "cat-refs-refsalt.pdf");
		pdftk(TESTFILES_FOLDER + "refs.pdf", TESTFILES_FOLDER + "refsalt.pdf", "cat", "output", "-");
		assertPdfEqualsAsSVG(expected, systemOut.getLogAsBytes());
	}

	@Test
	public void cat_rotate_page_no_op() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "1north", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_rotate_range_no_op() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "1-1north", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_rotate_page() {
		pdftk(TESTFILES_FOLDER + "blank.pdf", "cat", "1east", "output", "-");
	}

	@Test
	public void cat_rotate_range() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "1east", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "blank.pdf", "cat", "1-1east", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_exclude_range() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "1-3", "6-8", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "~4-5", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_include_exclude_range() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "2-3", "6-7", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "2-end~4-5~end", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_even() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "2", "4", "6", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "2-7even", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_odd() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "3", "5", "7", "output", "-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "2-7odd", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void cat_handles() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", TESTFILES_FOLDER + "refsalt.pdf", "cat", "output", "-");
		byte[] actual = getPdf("A=" + TESTFILES_FOLDER + "refs.pdf", "B=" + TESTFILES_FOLDER + "refsalt.pdf", "cat",
				"B", "A", "output", "-");
	}

	@Test
	public void shuffle_interleaves_pages() {
		byte[] expected = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "1", "5", "2", "6", "3", "7", "4", "8", "output",
				"-");
		byte[] actual = getPdf(TESTFILES_FOLDER + "refs.pdf", "shuffle", "1-4", "5-8", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void keep_first_id() throws IOException {
		byte[] output = getPdf(TESTFILES_FOLDER + "refs.pdf", TESTFILES_FOLDER + "refsalt.pdf", "cat", "output", "-",
				"keep_first_id");
		String pdf = new String(output, StandardCharsets.ISO_8859_1);
		assertThat(pdf, containsString("bd6422c43e91bb02c8ee9934b8477fef"));
		assertThat(pdf, not(containsString("7e5330fdc250bd695115b035a41800ef")));
	}

	@Test
	public void keep_final_id() throws IOException {
		byte[] output = getPdf(TESTFILES_FOLDER + "refs.pdf", TESTFILES_FOLDER + "refsalt.pdf", "cat", "output", "-",
				"keep_final_id");
		String pdf = new String(output, StandardCharsets.ISO_8859_1);
		assertThat(pdf, containsString("7e5330fdc250bd695115b035a41800ef"));
		assertThat(pdf, not(containsString("bd6422c43e91bb02c8ee9934b8477fef")));
	}

	@Test
	public void cat_to_file_twice_in_a_row() throws IOException {
		String output1 = tmpDirectory.getRoot().getPath() + "/output1.pdf";
		String output2 = tmpDirectory.getRoot().getPath() + "/output2.pdf";
		pdftk(TESTFILES_FOLDER + "refs.pdf", "cat", "output", output1);
		pdftk(TESTFILES_FOLDER + "refs.pdf", "cat", "output", output2);
		assertPdfEqualsAsSVG(slurpBytes(output1), slurpBytes(output2));
	}

	@Test
	public void duplicate_stdin() throws IOException {
		InputStream stdinMock = new FileInputStream(TESTFILES_FOLDER + "blank.pdf");
		InputStream originalIn = System.in;
		System.setIn(stdinMock);
		pdftk("A=-", "cat", "A", "A", "A", "output", "-");
		System.setIn(originalIn);
	}
};
