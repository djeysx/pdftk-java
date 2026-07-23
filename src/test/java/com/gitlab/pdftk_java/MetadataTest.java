package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertNull;
import static org.hamcrest.CoreMatchers.equalTo;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.PdfStamper;
import org.openpdf.text.pdf.PdfDictionary;
import org.openpdf.text.pdf.PdfName;
import org.openpdf.text.pdf.PdfArray;
import org.openpdf.text.pdf.PdfBoolean;
import java.io.FileOutputStream;
import java.io.IOException;

public class MetadataTest extends BlackBox {
  @Test
  public void drop_xmp_removes_metadata() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/dropped.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "output", output, "drop_xmp");
    PdfReader reader = new PdfReader(output);
    assertNull(reader.getCatalog().get(PdfName.METADATA));
    reader.close();
  }

  @Test
  public void drop_xfa_removes_xfa() throws IOException, org.openpdf.text.DocumentException {
    String withXfa = tmpDirectory.getRoot().getPath() + "/with-xfa.pdf";
    PdfReader src = new PdfReader(TESTFILES_FOLDER + "form.pdf");
    PdfStamper stamper = new PdfStamper(src, new FileOutputStream(withXfa));
    PdfDictionary acroForm = (PdfDictionary) PdfReader.getPdfObject(src.getCatalog().get(PdfName.ACROFORM));
    acroForm.put(PdfName.XFA, new PdfArray());
    stamper.close();
    src.close();

    String output = tmpDirectory.getRoot().getPath() + "/dropped.pdf";
    pdftk(withXfa, "output", output, "drop_xfa");
    PdfReader reader = new PdfReader(output);
    PdfDictionary outAcroForm = (PdfDictionary) PdfReader.getPdfObject(reader.getCatalog().get(PdfName.ACROFORM));
    assertNull(outAcroForm.get(PdfName.XFA));
    reader.close();
  }

  @Test
  public void need_appearances_sets_flag() throws IOException {
    String output = tmpDirectory.getRoot().getPath() + "/na.pdf";
    pdftk(TESTFILES_FOLDER + "form.pdf", "output", output, "need_appearances");
    PdfReader reader = new PdfReader(output);
    PdfDictionary acroForm = (PdfDictionary) PdfReader.getPdfObject(reader.getCatalog().get(PdfName.ACROFORM));
    assertThat(acroForm.getAsBoolean(PdfName.NEEDAPPEARANCES), equalTo(PdfBoolean.PDFTRUE));
    reader.close();
  }
};
