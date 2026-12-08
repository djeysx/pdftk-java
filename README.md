# pdftk-java

`pdftk-java` is a Java port of [pdftk](https://www.pdflabs.com/tools/pdftk-server/),
the command-line tool for everyday PDF work: merging and splitting documents,
rotating pages, filling forms, encrypting/decrypting, stamping, dumping and
updating metadata, and more.

This repository is a **fork** of the (apparently abandoned) upstream
[pdftk-java](https://gitlab.com/pdftk-java/pdftk) project. The goal of this
fork is to keep the project alive: modernize the build and dependencies, and
fix bugs.

## Build

Requirements:

- Java 21
- Maven

```
mvn clean package
```

This produces two jars in `target/`:

- `pdftk-java-<version>.jar` — standard jar, requires the dependencies
  declared in [pom.xml](pom.xml) on the classpath.
- `pdftk-java-<version>-all.jar` — standalone jar with all dependencies
  bundled, built by the `maven-assembly-plugin`. Only a JRE is required to
  run it.

## Usage

Run the standalone jar with `java -jar`:

```
java -jar target/pdftk-java-<version>-all.jar --help
```

A few common operations:

```
# Merge several PDFs into one
pdftk 1.pdf 2.pdf 3.pdf cat output merged.pdf

# Extract pages 1 to 5 into a new PDF
pdftk in.pdf cat 1-5 output out.pdf

# Split every page into its own PDF file
pdftk in.pdf burst

# Fill a form with data from an FDF file
pdftk form.pdf fill_form data.fdf output filled.pdf

# Encrypt with a user password, AES-256
pdftk in.pdf output out.pdf encrypt_aes256 user_pw PROMPT

# Dump a PDF's metadata and bookmarks
pdftk in.pdf dump_data
```

See `pdftk --help` or the [man page](pdftk.1) for the full list of operations
and options.

## Differences with the upstream fork

Compared to the upstream [pdftk-java](https://gitlab.com/pdftk-java/pdftk)
project this fork was created from (see [CHANGELOG.md](CHANGELOG.md) for
details):

- Build migrated from Gradle/Ant to **Maven**, targeting **Java 21**.
- The bundled, modified copy of the old iText/lowagie library was replaced
  by an external **[OpenPDF](https://github.com/LibrePDF/OpenPDF)**
  dependency.
- Added **AES-256** output encryption (`encrypt_aes256`).
- Fixed a bug where document metadata was altered by OpenPDF.
- Updated dependencies (BouncyCastle, commons-lang3, commons-text).
- General code modernization (Java naming conventions, resource handling,
  exception handling, formatting) with no intended functional change.
- Maven `groupId` changed to `io.github.djeysx`.
- Project migrated from GitLab to GitHub.

### Known differences with the original pdftk (C++)

These differences with respect to the original C++ pdftk are intended.
Issue reports about other differences are welcome.

- Does not ask for owner password if not needed.
- Does not report some structure-only form fields.
- Reports some missing values in multi-valued form fields.
- Does not escape form fields if UTF-8 output is selected.
- Report entries may be in a different order.
- Reports annotations other than links.

## License

This project is licensed under the GPLv2, see [LICENSE](LICENSE). It is
derived from [pdftk](license_gpl_pdftk), also GPL-licensed.

## Links / credits

- Upstream fork: [pdftk-java](https://gitlab.com/pdftk-java/pdftk)
- Original project: [pdftk (C++)](https://www.pdflabs.com/tools/pdftk-server/)
- This fork: https://gitlab.com/djeysx/pdftk-java

## Bug reports / contributing

Issues and feature requests can be reported on this fork's
[GitLab repository](https://gitlab.com/djeysx/pdftk-java). Contributions are
welcome as small, focused merge requests with a clear description of the
change.
