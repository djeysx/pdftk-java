package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.junit.Assert.assertThat;
import static org.hamcrest.CoreMatchers.containsString;

public class ReaderTest extends BlackBox {
  @Test
  public void mergerequest21() {
    // Malformed PDF with circular page tree — OpenPDF raises StackOverflowError (exit 1)
    pdftk_error(1, TESTFILES_FOLDER + "CVE-2007-0103_AcrobatReader", "output", "/dev/null");
    assertThat(systemErr.getLog(), containsString("Failed to open"));
  }

  public void mergerequest21_2() {
    pdftk_error(1, TESTFILES_FOLDER + "CVE-2007-0103_AcrobatReader_mutated", "output", "/dev/null");
    assertThat(systemErr.getLog(), containsString("Failed to open"));
  }
};
