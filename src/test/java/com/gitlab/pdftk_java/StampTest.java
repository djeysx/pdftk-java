package com.gitlab.pdftk_java;

import org.junit.Test;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;

public class StampTest extends BlackBox {

  void stdin_operation(String operation) throws IOException {
    byte[] expected = getPdf(TESTFILES_FOLDER + "blank.pdf", operation, TESTFILES_FOLDER + "duck.pdf", "output", "-");
    InputStream stdinMock = new FileInputStream(TESTFILES_FOLDER + "blank.pdf");
    InputStream originalIn = System.in;
    System.setIn(stdinMock);
    byte[] actual = getPdf("-", operation, TESTFILES_FOLDER + "duck.pdf", "output", "-");
    System.setIn(originalIn);
    assertPdfEqualsAsSVG(expected, actual);
  }

  void operation_stdin(String operation) throws IOException {
    byte[] expected = getPdf(TESTFILES_FOLDER + "blank.pdf", operation, TESTFILES_FOLDER + "duck.pdf", "output", "-");
    InputStream stdinMock = new FileInputStream(TESTFILES_FOLDER + "duck.pdf");
    InputStream originalIn = System.in;
    System.setIn(stdinMock);
    byte[] actual = getPdf(TESTFILES_FOLDER + "blank.pdf", operation, "-", "output", "-");
    System.setIn(originalIn);
    assertPdfEqualsAsSVG(expected, actual);
  }

  @Test
  public void stdin_background() throws IOException {
    stdin_operation("background");
  }

  @Test
  public void stdin_multibackground() throws IOException {
    stdin_operation("multibackground");
  }

  @Test
  public void stdin_stamp() throws IOException {
    stdin_operation("stamp");
  }

  @Test
  public void stdin_multistamp() throws IOException {
    stdin_operation("multistamp");
  }

  @Test
  public void background_stdin() throws IOException {
    operation_stdin("background");
  }

  @Test
  public void multibackground_stdin() throws IOException {
    operation_stdin("multibackground");
  }

  @Test
  public void stamp_stdin() throws IOException {
    operation_stdin("stamp");
  }

  @Test
  public void multistamp_stdin() throws IOException {
    operation_stdin("multistamp");
  }

};
