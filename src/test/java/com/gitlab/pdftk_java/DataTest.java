package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThat;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.not;
import java.io.IOException;

public class DataTest extends BlackBox {
  @Test
  public void dump_data() throws IOException {
    pdftk(TESTFILES_FOLDER + "blank.pdf", "dump_data_utf8");
    String expectedData = slurp(TESTFILES_FOLDER + "blank.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void dump_data_xml() throws IOException {
    pdftk(TESTFILES_FOLDER + "blank.pdf", "dump_data");
    String expectedData = slurp(TESTFILES_FOLDER + "blank.xmlesc.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void dump_data_invalid_outlines() throws IOException {
    pdftk(TESTFILES_FOLDER + "issue123.pdf", "dump_data_utf8");
    String expectedData = slurp(TESTFILES_FOLDER + "issue123.data");
    assertEquals(expectedData, systemOut.getLog());
  }

  @Test
  public void idempotent() {
    pdftk(TESTFILES_FOLDER + "refs.pdf", "dump_data_utf8");
    String expectedData = systemOut.getLog();
    systemIn.provideLines(expectedData);
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", output);
    assertEquals(expectedData, systemOut.getLog());
    assertEquals("", systemErr.getLog());
  }

  @Test
  public void update_info_utf8_does_not_decode_entities() {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    systemIn.provideLines("InfoBegin", "InfoKey: Title", "InfoValue: caf&#233;");
    pdftk(TESTFILES_FOLDER + "blank.pdf", "update_info_utf8", "-", "output", output);
    pdftk(output, "dump_data_utf8");
    assertThat(systemOut.getLog(), containsString("InfoValue: caf&#233;"));
  }

  @Test
  public void update_info_decodes_xml_entities() {
    String output = tmpDirectory.getRoot().getPath()+"/output2.pdf";
    systemIn.provideLines("InfoBegin", "InfoKey: Title", "InfoValue: caf&#233;");
    pdftk(TESTFILES_FOLDER + "blank.pdf", "update_info", "-", "output", output);
    pdftk(output, "dump_data_utf8");
    assertThat(systemOut.getLog(), containsString("InfoValue: café"));
  }

  @Test
  public void update_info_incomplete_record() {
    systemIn.provideLines("InfoBegin", "InfoKey: Title", " ","InfoBegin", "InfoKey: Author", " ");
    pdftk(TESTFILES_FOLDER + "blank.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("data info record not valid"));
  }

  @Test
  public void update_page_labels_new() {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    String[] data = {"PageLabelBegin",
                     "PageLabelNewIndex: 3",
                     "PageLabelStart: 3",
                     "PageLabelPrefix: p",
                     "PageLabelNumStyle: LowercaseRomanNumerals"};
    systemIn.provideLines(data);
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", output);
    pdftk(output, "dump_data_utf8");
    assertThat(systemOut.getLog(), containsString(String.join("\n",data)));
  }

  @Test
  public void update_page_labels_replace() {
    String output1 = tmpDirectory.getRoot().getPath()+"/output1.pdf";
    String output2 = tmpDirectory.getRoot().getPath()+"/output2.pdf";
    String[] data1 = {"PageLabelBegin",
                      "PageLabelNewIndex: 3",
                      "PageLabelStart: 3",
                      "PageLabelNumStyle: LowercaseRomanNumerals"};
    String[] data2 = {"PageLabelBegin",
                      "PageLabelNewIndex: 4",
                      "PageLabelStart: 4",
                      "PageLabelNumStyle: UppercaseRomanNumerals"};
    systemIn.provideLines(data1);
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", output1);
    systemIn.provideLines(data2);
    pdftk(output1, "update_info", "-", "output", output2);
    pdftk(output2, "dump_data_utf8");
    assertThat(systemOut.getLog(), not(containsString(String.join("\n",data1))));
    assertThat(systemOut.getLog(), containsString(String.join("\n",data2)));
  }

  @Test
  public void update_page_labels_badindex() {
    systemIn.provideLines("PageLabelBegin",
                          "PageLabelNewIndex: -1",
                          "PageLabelStart: 3",
                          "PageLabelNumStyle: LowercaseRomanNumerals");
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("page label record not valid"));
  }

  @Test
  public void update_page_labels_badstart() {
    systemIn.provideLines("PageLabelBegin",
                          "PageLabelNewIndex: 3",
                          "PageLabelStart: -1",
                          "PageLabelNumStyle: LowercaseRomanNumerals");
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("page label record not valid"));
  }

  @Test
  public void update_page_labels_badstyle() {
    systemIn.provideLines("PageLabelBegin",
                          "PageLabelNewIndex: 3",
                          "PageLabelStart: 3",
                          "PageLabelNumStyle: NotAStyle");
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("PageLabelNumStyle: invalid value NotAStyle"));
    assertThat(systemErr.getLog(), containsString("page label record not valid"));
  }

  @Test
  public void update_page_media_replace() {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    String[] data = {"PageMediaBegin",
                     "PageMediaNumber: 3",
                     "PageMediaRotation: 90",
                     "PageMediaRect: 1 1 611 791",
                     "PageMediaCropRect: 2 2 610 792"};
    String[] expect = {data[0],data[1],data[2],data[3],"PageMediaDimensions: 610 790",data[4]};
    systemIn.provideLines(data);
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", output);
    pdftk(output, "dump_data_utf8");
    assertThat(systemOut.getLog(), containsString(String.join("\n",expect)));
  }

  @Test
  public void update_page_media_badpage() {
    systemIn.provideLines("PageMediaBegin",
                          "PageMediaNumber: 42",
                          "PageMediaRotation: 90",
                          "PageMediaRect: 1 1 611 791",
                          "PageMediaCropRect: 2 2 610 792");
    pdftk_error(3, TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("page 42 not found"));
  }

  @Test
  public void update_page_media_badrotation() {
    systemIn.provideLines("PageMediaBegin",
                          "PageMediaNumber: 3",
                          "PageMediaRotation: 45",
                          "PageMediaRect: 1 1 611 791",
                          "PageMediaCropRect: 2 2 610 792");
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("page media record not valid"));
  }

  @Test
  public void update_page_media_badrect() {
    systemIn.provideLines("PageMediaBegin",
                          "PageMediaNumber: 3",
                          "PageMediaRect: 1 1 611");
    pdftk(TESTFILES_FOLDER + "refs.pdf", "update_info", "-", "output", "-");
    assertThat(systemErr.getLog(), containsString("page media record not valid"));
  }

};
