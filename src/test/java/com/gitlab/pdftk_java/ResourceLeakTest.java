package com.gitlab.pdftk_java;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Assume;
import org.junit.Test;

// Regression tests for the requirement that pdftk operations can be invoked
// repeatedly in the same JVM without leaking open file descriptors. Relies on
// /proc/self/fd (Linux-only); skips itself elsewhere via Assume.
public class ResourceLeakTest extends BlackBox {
	private static final Path PROC_SELF_FD = Paths.get("/proc/self/fd");
	private static final long TOLERANCE = 5;
	private static final int WARMUP_RUNS = 5;
	private static final int MEASURED_RUNS = 50;

	private long countOpenFds() {
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(PROC_SELF_FD)) {
			long count = 0;
			for (@SuppressWarnings("unused")
			Path p : stream) {
				count++;
			}
			return count;
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private void assertNoFdGrowth(String label, Runnable warmup, Runnable operation) {
		Assume.assumeTrue(Files.isDirectory(PROC_SELF_FD));
		warmup.run();
		long before = countOpenFds();
		operation.run();
		long after = countOpenFds();
		assertTrue(label + ": open file descriptor count grew from " + before + " to " + after, after <= before + TOLERANCE);
	}

	@Test
	public void repeated_cat_to_file_does_not_leak_file_descriptors() throws IOException {
		String input = TESTFILES_FOLDER + "refs.pdf";
		assertNoFdGrowth("cat", () -> {
			for (int i = 0; i < WARMUP_RUNS; i++) {
				pdftk(input, "cat", "output", newTmpFile("warmup" + i + ".pdf"));
			}
		}, () -> {
			for (int i = 0; i < MEASURED_RUNS; i++) {
				pdftk(input, "cat", "output", newTmpFile("loop" + i + ".pdf"));
			}
		});
	}

	@Test
	public void repeated_burst_does_not_leak_file_descriptors() throws IOException {
		String input = TESTFILES_FOLDER + "refs.pdf";
		assertNoFdGrowth("burst", () -> {
			for (int i = 0; i < 3; i++) {
				pdftk(input, "burst", "output", newTmpFolder("burst_warmup" + i) + "/pg_%02d.pdf");
			}
		}, () -> {
			for (int i = 0; i < 20; i++) {
				pdftk(input, "burst", "output", newTmpFolder("burst_loop" + i) + "/pg_%02d.pdf");
			}
		});
	}

	@Test
	public void repeated_dump_data_does_not_leak_file_descriptors() throws IOException {
		String input = TESTFILES_FOLDER + "refs.pdf";
		assertNoFdGrowth("dump_data", () -> {
			for (int i = 0; i < WARMUP_RUNS; i++) {
				pdftk(input, "dump_data", "output", newTmpFile("dump_warmup" + i + ".txt"));
			}
		}, () -> {
			for (int i = 0; i < MEASURED_RUNS; i++) {
				pdftk(input, "dump_data", "output", newTmpFile("dump_loop" + i + ".txt"));
			}
		});
	}

	@Test
	public void repeated_update_info_from_file_does_not_leak_file_descriptors() throws IOException {
		String input = TESTFILES_FOLDER + "refs.pdf";
		String infoFile = newTmpFile("info.txt");
		Files.write(Paths.get(infoFile), "InfoBegin\nInfoKey: Title\nInfoValue: Test\n".getBytes());
		assertNoFdGrowth("update_info", () -> {
			for (int i = 0; i < WARMUP_RUNS; i++) {
				pdftk(input, "update_info", infoFile, "output", newTmpFile("update_warmup" + i + ".pdf"));
			}
		}, () -> {
			for (int i = 0; i < 30; i++) {
				pdftk(input, "update_info", infoFile, "output", newTmpFile("update_loop" + i + ".pdf"));
			}
		});
	}

	@Test
	public void repeated_cat_to_stdout_keeps_system_out_usable() {
		for (int i = 0; i < 3; i++) {
			byte[] out = getPdf(TESTFILES_FOLDER + "refs.pdf", "cat", "output", "-");
			assertTrue("expected non-empty PDF output on iteration " + i, out.length > 0);
		}
	}

	private String newTmpFile(String name) {
		try {
			return tmpDirectory.newFile(name).getAbsolutePath();
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}

	private String newTmpFolder(String name) {
		try {
			return tmpDirectory.newFolder(name).getAbsolutePath();
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
	}
}
