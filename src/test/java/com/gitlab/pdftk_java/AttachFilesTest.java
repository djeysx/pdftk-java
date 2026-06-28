package com.gitlab.pdftk_java;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.io.IOException;

public class AttachFilesTest extends BlackBox {
  @Test
  public void no_attachment() {
    pdftk(TESTFILES_FOLDER + "blank.pdf", "unpack_files", "output", tmpDirectory.getRoot().getPath());
  }

  @Test
  public void attach_one_file() throws IOException {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "attach_files",
          TESTFILES_FOLDER + "blank.tex", "output", output);
    pdftk(output, "unpack_files", "output",
          tmpDirectory.getRoot().getPath());
    String expectedData = slurp(TESTFILES_FOLDER + "blank.tex");
    String attachedData = slurp(tmpDirectory.getRoot().getPath()+"/blank.tex");
    assertEquals(expectedData, attachedData);
  }

  @Test
  public void same_file_twice() throws IOException {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    String output2 = tmpDirectory.getRoot().getPath()+"/output2.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "attach_files", TESTFILES_FOLDER + "blank.tex",
          "output", output);
    pdftk(output, "attach_files", TESTFILES_FOLDER + "blank.tex", "output", output2);
    pdftk(output2, "unpack_files", "output", tmpDirectory.getRoot().getPath());
    String expectedData = slurp(TESTFILES_FOLDER + "blank.tex");
    String attachedData = slurp(tmpDirectory.getRoot().getPath()+"/blank.tex");
    assertEquals(expectedData, attachedData);
  }

  @Test
  public void attach_to_page() throws IOException {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "attach_files",
          TESTFILES_FOLDER + "blank.tex", "to_page", "1", "output", output);
    pdftk(output, "unpack_files", "output",
          tmpDirectory.getRoot().getPath());
    String expectedData = slurp(TESTFILES_FOLDER + "blank.tex");
    String attachedData = slurp(tmpDirectory.getRoot().getPath()+"/blank.tex");
    assertEquals(expectedData, attachedData);
  }

  @Test
  public void attach_relation() throws IOException {
    String output = tmpDirectory.getRoot().getPath()+"/output.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "attach_files",
          TESTFILES_FOLDER + "blank.tex", "relation", "Source", "output", output);
    pdftk(output, "unpack_files", "output",
          tmpDirectory.getRoot().getPath());
    String expectedData = slurp(TESTFILES_FOLDER + "blank.tex");
    String attachedData = slurp(tmpDirectory.getRoot().getPath()+"/blank.tex");
    assertEquals(expectedData, attachedData);
  }
};
