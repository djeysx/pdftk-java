package com.gitlab.pdftk_java;

import org.junit.Test;

import java.io.IOException;

public class BurstTest extends BlackBox {
	@Test
	public void burst_issue18() throws IOException {
		String pattern = tmpDirectory.getRoot().getPath() + "/page%04d.pdf";
		pdftk(TESTFILES_FOLDER + "issue18.pdf", "burst", "output", pattern);
	}

	@Test
	public void burst_issue90() throws IOException {
		String pattern = tmpDirectory.getRoot().getPath() + "/page%04d.pdf";
		pdftk(TESTFILES_FOLDER + "issue90.pdf", "burst", "output", pattern);
	}

	@Test
	public void burst_twice_in_a_row() throws IOException {
		String pattern1 = tmpDirectory.newFolder("first").getPath() + "/page%04d.pdf";
		String pattern2 = tmpDirectory.newFolder("second").getPath() + "/page%04d.pdf";
		pdftk(TESTFILES_FOLDER + "issue18.pdf", "burst", "output", pattern1);
		pdftk(TESTFILES_FOLDER + "issue18.pdf", "burst", "output", pattern2);
	}
};
