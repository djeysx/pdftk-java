package com.gitlab.pdftk_java;

import static org.junit.Assert.assertEquals;
import org.junit.Test;
import java.io.IOException;

public class DataFieldsTest extends BlackBox {
  @Test
  public void ignore_field_with_successor_names() throws IOException {
    pdftk(TESTFILES_FOLDER + "issue19.pdf", "dump_data_fields");
    String expectedData = slurp(TESTFILES_FOLDER + "issue19.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void escape_unicode() throws IOException {
    pdftk(TESTFILES_FOLDER + "issue21.pdf", "dump_data_fields");
    String expectedData = slurp(TESTFILES_FOLDER + "issue21.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void dump_data_fields_utf8_options() throws IOException {
    pdftk(TESTFILES_FOLDER + "form-pdfdocencoding.pdf", "dump_data_fields_utf8");
    String expectedData = slurp(TESTFILES_FOLDER + "form-pdfdocencoding.data");
    assertEquals(expectedData, systemOut.getLog());
  }
};
