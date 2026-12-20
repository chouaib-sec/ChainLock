# Third-party components

Dependencies and versions are declared in `pom.xml`. They include OpenJFX,
SQLite JDBC, Apache Tika, OpenCSV, OpenPDF, Ikonli, SLF4J and JUnit.
Their distributions carry their respective license terms.

## Optional fonts

The application currently falls back to system fonts when the optional TTF
files are absent. Fraunces, Inter, IBM Plex Mono and Caveat are intended for
the font slots in `src/main/resources/fonts`. When adding these files, include
the corresponding SIL Open Font License text supplied with each font and
retain its copyright notices.
