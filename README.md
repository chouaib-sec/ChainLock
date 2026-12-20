![ChainLock — Digital evidence. Traceable custody.](docs/chainlock-banner.svg)

# ChainLock

**Evidence you can trust.**

ChainLock is a local JavaFX desktop tool for reviewing exported Windows
security logs and evidence files. It fingerprints files, identifies rule-based
patterns, visualizes findings on a Board and maintains a hash-linked custody log.

## Run

Install Java 21 and Maven, then run from the project directory.

```powershell
mvn test
mvn javafx:run
mvn package
java -jar target/chainlock-1.0.0.jar
```

The database defaults to `~/.chainlock/chainlock.db`. Set the JVM property
`chainlock.db` to choose another location.

## Screenshots

![Board](docs/screenshots/board.png)

![Evidence](docs/screenshots/evidence-drawer.png)

![Chain](docs/screenshots/chain-intact.png)

## How to demo

1. Choose **Load demo case** on a fresh installation, or open the existing demo.
2. Select Board cards and use **Replay** to review the timeline.
3. In Evidence, verify a file and open **Integrity lab**. The lab changes a
   temporary copy and deletes it afterward.
4. In Chain, select a link and inspect its hash inputs.
5. Use **… → Demo tools → Simulate tampering (edit row 3)**, then
   **Restore original**. These tools operate only on the registered demo case.
6. Export a PDF to a new filename using the menu.

For a manual demonstration, create a case, add the three sample files from
`src/main/resources/sample-data`, import logs.csv and run analysis. DemoDataService
sets the sample copies' modification times. Manual copies need those timestamps
set for the file-timing findings to appear.

## Architecture

```mermaid
flowchart TD
    UI[JavaFX UI] --> S[Java services]
    S --> R[Detection rules]
    S --> D[JDBC DAOs]
    D --> DB[(SQLite)]
    S --> F[Local evidence]
    S --> P[PDF report]
```

See [architecture notes](docs/architecture.md) and [CSV import details](docs/log-import.md).

## Implementation

Java 21, Maven, JavaFX, SQLite JDBC, Apache Tika, OpenCSV, OpenPDF, Ikonli,
SLF4J and JUnit 5. The persistence layer uses JDBC DAOs. Hibernate is not used.
Static TTF fonts are optional and system fallbacks are used when absent.

