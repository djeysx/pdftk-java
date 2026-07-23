package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.junit.Assert.assertThat;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class CompressTest extends BlackBox {
  @Test
  public void uncompress_removes_flate() throws IOException {
    byte[] output = getPdf(TESTFILES_FOLDER + "blank.pdf", "output", "-", "uncompress");
    assertThat(new String(output, StandardCharsets.ISO_8859_1), not(containsString("FlateDecode")));
  }

  @Test
  public void uncompress_preserves_content() throws IOException {
    byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
    byte[] actual = getPdf(TESTFILES_FOLDER + "blank.pdf", "output", "-", "uncompress");
    assertPdfEqualsAsSVG(expected, actual);
  }

  @Test
  public void uncompress_then_compress_restores_flate() throws IOException {
    byte[] output = getPdf(TESTFILES_FOLDER + "blank.pdf", "output", "-", "uncompress", "compress");
    assertThat(new String(output, StandardCharsets.ISO_8859_1), containsString("FlateDecode"));
  }
};
