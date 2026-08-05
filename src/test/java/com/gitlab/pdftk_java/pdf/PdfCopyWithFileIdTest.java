package com.gitlab.pdftk_java.pdf;

import static org.junit.Assert.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;

import org.junit.Test;
import org.openpdf.text.Document;

// Unit tests for the resource-management behavior of PdfCopyWithFileId.close():
// it must close the real output stream it was given, be idempotent, and must
// never close System.out (which would break later invocations writing to stdout
// in the same JVM).
public class PdfCopyWithFileIdTest {

	private static class CountingOutputStream extends ByteArrayOutputStream {
		int closeCount = 0;

		@Override
		public void close() throws IOException {
			closeCount++;
			super.close();
		}
	}

	@Test
	public void close_closes_the_real_output_stream() throws Exception {
		CountingOutputStream out = new CountingOutputStream();
		PdfCopyWithFileId writer = new PdfCopyWithFileId(new Document(), out);
		writer.close();
		assertEquals(1, out.closeCount);
	}

	@Test
	public void close_is_idempotent() throws Exception {
		CountingOutputStream out = new CountingOutputStream();
		PdfCopyWithFileId writer = new PdfCopyWithFileId(new Document(), out);
		writer.close();
		writer.close();
		assertEquals(1, out.closeCount);
	}

	@Test
	public void close_does_not_close_system_out() throws Exception {
		CountingOutputStream fakeOutBuffer = new CountingOutputStream();
		PrintStream fakeOut = new PrintStream(fakeOutBuffer);
		PrintStream original = System.out;
		System.setOut(fakeOut);
		try {
			PdfCopyWithFileId writer = new PdfCopyWithFileId(new Document(), System.out);
			writer.close();
			assertEquals(0, fakeOutBuffer.closeCount);
		} finally {
			System.setOut(original);
		}
	}
}
