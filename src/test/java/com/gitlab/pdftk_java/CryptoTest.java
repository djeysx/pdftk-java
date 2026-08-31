package com.gitlab.pdftk_java;

import org.junit.Test;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.CoreMatchers.containsString;
import java.io.IOException;

public class CryptoTest extends BlackBox {
	@Test
	public void set_password() {
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", "/dev/null", "owner_pw", "\"'**", "user_pw", "**\"'");
	}

	@Test
	public void idempotent_aes() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "encrypt_aes128", "user_pw",
				"correcthorsebatterystaple");
		byte[] actual = getPdf(encrypted, "input_pw", "correcthorsebatterystaple", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void idempotent_aes256() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted256.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "encrypt_aes256", "user_pw",
				"correcthorsebatterystaple");
		byte[] actual = getPdf(encrypted, "input_pw", "correcthorsebatterystaple", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void aes256_non_ascii_password() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted256utf8.pdf";
		String password = "clé-de-chiffrementé";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "encrypt_aes256", "user_pw", password);
		byte[] actual = getPdf(encrypted, "input_pw", password, "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void idempotent_rc4() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "encrypt_128bit", "user_pw",
				"correcthorsebatterystaple");
		byte[] actual = getPdf(encrypted, "input_pw", "correcthorsebatterystaple", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void idempotent_rc4_40bit() throws IOException {
		byte[] expected = slurpBytes(TESTFILES_FOLDER + "blank.pdf");
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted40.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "encrypt_40bit", "user_pw",
				"correcthorsebatterystaple");
		byte[] actual = getPdf(encrypted, "input_pw", "correcthorsebatterystaple", "output", "-");
		assertPdfEqualsAsSVG(expected, actual);
	}

	@Test
	public void no_password_fails() {
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "user_pw", "correcthorsebatterystaple");
		pdftk_error(1, encrypted, "output", "-");
		assertThat(systemErr.getLog(), containsString("OWNER OR USER PASSWORD REQUIRED, but not given"));
	}

	@Test
	public void wrong_password_fails() {
		String encrypted = tmpDirectory.getRoot().getPath() + "/encrypted.pdf";
		pdftk(TESTFILES_FOLDER + "blank.pdf", "output", encrypted, "user_pw", "correcthorsebatterystaple");
		pdftk_error(1, encrypted, "input_pw", "Tr0ub4dor&3", "output", "-");
		assertThat(systemErr.getLog(), containsString("OWNER OR USER PASSWORD REQUIRED, but incorrect"));
	}
};
