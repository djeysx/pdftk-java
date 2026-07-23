package com.gitlab.pdftk_java;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertNotNull;
import static org.hamcrest.CoreMatchers.containsString;
import org.junit.Test;
import org.openpdf.text.pdf.AcroFields;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfReader;
import java.io.IOException;

public class FormTest extends BlackBox {
  @Test
  public void dump_data_fields() throws IOException {
    pdftk(TESTFILES_FOLDER + "form.pdf", "dump_data_fields");
    String expectedData = slurp(TESTFILES_FOLDER + "form.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void generate_fdf() throws IOException {
    pdftk(TESTFILES_FOLDER + "form.pdf", "generate_fdf", "output", "-");
    byte[] expectedData = slurpBytes(TESTFILES_FOLDER + "form.fdf");
    assertArrayEquals(expectedData, systemOut.getLogAsBytes());
  }

  @Test
  public void generate_fdf_issue88() throws IOException {
    pdftk(TESTFILES_FOLDER + "issue88.pdf", "generate_fdf", "output", "-");
    byte[] expectedData = slurpBytes(TESTFILES_FOLDER + "issue88.fdf");
    assertArrayEquals(expectedData, systemOut.getLogAsBytes());
  }

  @Test
  public void fill_from_fdf() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/filled.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.fdf", "output", output);
    pdftk(output, "dump_data_fields");
    assertThat(systemOut.getLog(), containsString("FieldValue: It was the best of times, it was the worst of times"));
  }

  @Test
  public void dump_data_fields_utf8_options() throws IOException {
    pdftk(TESTFILES_FOLDER + "form-pdfdocencoding.pdf", "dump_data_fields_utf8");
    String expectedData = slurp(TESTFILES_FOLDER + "form-pdfdocencoding.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void generate_fdf_utf8_options() throws IOException {
    pdftk(TESTFILES_FOLDER + "form-pdfdocencoding.pdf", "generate_fdf", "output", "-");
    byte[] expectedData = slurpBytes(TESTFILES_FOLDER + "form-pdfdocencoding.fdf");
    assertArrayEquals(expectedData, systemOut.getLogAsBytes());
  }

  @Test
  public void fill_from_fdf_utf8_options() throws IOException {
    pdftk(TESTFILES_FOLDER + "form-pdfdocencoding.pdf", "fill_form", TESTFILES_FOLDER + "form-pdfdocencoding-filled.fdf", "output", "-");
  }

  @Test
  public void replace_font_ttf() throws IOException {
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.fdf", "output", "-", "replacement_font", TESTFILES_FOLDER + "D-DIN.ttf");
    // a valid replacement font must load silently; the pre-fix code always warned here
    assertEquals("", systemErr.getLog());
  }

  @Test
  public void replace_font_cff() throws IOException {
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.fdf", "output", "-", "replacement_font", TESTFILES_FOLDER + "D-DIN.otf");
    assertEquals("", systemErr.getLog());
  }

  @Test
  public void replace_font_missing_warns() {
    pdftk_error(3 /* ErrorCode.WARNING */, TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.fdf", "output", "/dev/null", "replacement_font", TESTFILES_FOLDER + "does-not-exist.ttf");
    assertThat(systemErr.getLog(), containsString("could not find replacement font"));
  }

  @Test
  public void fill_from_xfdf() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/filled.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.xfdf", "output", output);
    pdftk(output, "dump_data_fields");
    assertThat(systemOut.getLog(), containsString("FieldValue: It was the best of times, it was the worst of times"));
    assertThat(systemOut.getLog(), containsString("FieldValue: Yes"));
    assertThat(systemOut.getLog(), containsString("FieldValue: 2"));
  }

  @Test
  public void fill_from_xfdf_richtext() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/filled.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled-richtext.xfdf", "output", output);
    PdfReader reader = new PdfReader(output);
    AcroFields.Item item = reader.getAcroFields().getFieldItem("TextBox1");
    assertNotNull(item.getMerged(0).get(PdfName.RV));
    reader.close();
  }

  @Test
  public void flatten_removes_fields() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/flattened.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "fill_form", TESTFILES_FOLDER + "form-filled.fdf", "output", output, "flatten");
    pdftk(output, "dump_data_fields");
    assertEquals("", systemOut.getLog());
  }

};
