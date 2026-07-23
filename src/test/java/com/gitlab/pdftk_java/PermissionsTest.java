package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public class PermissionsTest extends BlackBox {
  @Test
  public void allow_modify_contents() throws IOException {
    String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted,
          "owner_pw", "ownersecret", "allow", "ModifyContents");
    PdfReader reader = new PdfReader(encrypted, "ownersecret".getBytes(StandardCharsets.ISO_8859_1));
    int perms = reader.getPermissions();
    int mask = PdfWriter.ALLOW_MODIFY_CONTENTS | PdfWriter.ALLOW_ASSEMBLY | PdfWriter.ALLOW_PRINTING | PdfWriter.ALLOW_COPY;
    assertEquals(PdfWriter.ALLOW_MODIFY_CONTENTS | PdfWriter.ALLOW_ASSEMBLY, perms & mask);
    reader.close();
  }

  @Test
  public void allow_multiple_perms_combine() throws IOException {
    String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted,
          "owner_pw", "ownersecret", "allow", "Printing", "CopyContents");
    PdfReader reader = new PdfReader(encrypted, "ownersecret".getBytes(StandardCharsets.ISO_8859_1));
    int perms = reader.getPermissions();
    assertEquals(PdfWriter.ALLOW_PRINTING, perms & PdfWriter.ALLOW_PRINTING);
    assertEquals(PdfWriter.ALLOW_COPY | PdfWriter.ALLOW_SCREENREADERS, perms & (PdfWriter.ALLOW_COPY | PdfWriter.ALLOW_SCREENREADERS));
    assertEquals(0, perms & PdfWriter.ALLOW_MODIFY_CONTENTS);
    reader.close();
  }

  @Test
  public void allow_allfeatures() throws IOException {
    String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
    pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted,
          "owner_pw", "ownersecret", "allow", "AllFeatures");
    PdfReader reader = new PdfReader(encrypted, "ownersecret".getBytes(StandardCharsets.ISO_8859_1));
    int perms = reader.getPermissions();
    int expected = PdfWriter.ALLOW_PRINTING | PdfWriter.ALLOW_MODIFY_CONTENTS | PdfWriter.ALLOW_COPY
        | PdfWriter.ALLOW_MODIFY_ANNOTATIONS | PdfWriter.ALLOW_FILL_IN | PdfWriter.ALLOW_SCREENREADERS
        | PdfWriter.ALLOW_ASSEMBLY;
    assertEquals(expected, perms & expected);
    reader.close();
  }
};
