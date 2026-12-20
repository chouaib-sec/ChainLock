# ChainLock architecture

ChainLock is a local Java 21 / JavaFX desktop application for reviewing exported
Windows security logs and files. Its tagline is **Evidence you can trust.**
The application reads evidence in place, fingerprints it, imports log records,
runs deterministic detection rules, and records hash-linked custody actions.
The Board visualizes findings. Evidence and Chain provide the supporting detail.

## System context

```mermaid
flowchart LR
    U[Investigator] --> UI[ChainLock desktop]
    W[Windows Security log] --> PS[Get-WinEvent export script]
    PS --> CSV[UTF-8 CSV export]
    CSV --> UI
    F[Original evidence files] -->|Read only| UI
    UI --> DB[(Local SQLite database)]
    UI -->|New PDF report| PDF[Report file]
    UI -->|Temporary copy only| TMP[Integrity lab temp file]
```

The app works offline after dependencies are installed. It does not connect to
Windows Event Viewer or perform live monitoring. The optional PowerShell script
exports Security events separately and may require elevation.

## Layers and dependencies

```mermaid
flowchart TD
    L[Launcher] --> A[App / JavaFX lifecycle]
    A --> S[AppShell]
    S --> V[TopBar / BoardView / EvidencePage / ChainPage]
    V --> K[UI components / CSS / font registry]
    S --> SV[Pure Java services]
    V --> SV
    SV --> R[Rule interface and implementations]
    SV --> D[DAO layer]
    D --> DB[(SQLite)]
    SV --> FS[Local filesystem]
    SV --> T[OpenCSV / Apache Tika / OpenPDF]
    V --> FX[JavaFX / Ikonli]
```

Services contain business logic and do not import JavaFX. UI classes render
models and invoke services. DAOs use JDBC prepared statements for data access.
Database handles connections, foreign keys, busy timeout, and schema migration.
The app uses background JavaFX Tasks for operations such as hashing, importing,
analysis and PDF export. Small reads and some review actions run on the UI thread.

## Source map

| Package | Components and responsibility |
| --- | --- |
| `com.chainlock` | `Launcher` starts `App`; `App` initializes fonts, the database, the JavaFX scene and screenshot mode. |
| `model` | Immutable records `Case`, `Evidence`, `LogEvent`, `Finding`, `CustodyEntry`; `Severity` enum. |
| `db` | `Database`, `DbTime`, `DaoSupport`, `CaseDao`, `EvidenceDao`, `EventDao`, `FindingDao`, `CustodyDao`, `DemoToolsDao`. |
| `service` | `HashService`, `FileAnalyzer`, `EvidenceService`, `CustodyService`, `LogImportService`, `DetectionEngine`, `AnalysisService`, `TimelineService`, `BoardModelBuilder`, `ReviewService`, `IntegrityLabService`, `DemoDataService`, `DemoTamperService`, `ReportService`. |
| `rules` | `Rule`, `BruteForceRule`, `OffHoursRule`, `NewAccountRule`, `SuspiciousFileRule`. |
| `ui` | `AppShell`, `TopBar`, `BoardView`, `EventCard`, `StringLayer`, `DotGridCanvas`, `DetailPanel`, `EvidencePage`, `ChainPage`, `ChainArtwork`, `WorkspacePage`, `UiKit`. |
| `ui.theme` | `Theme` design constants and `FontRegistry` with system fallbacks. |

Resources live under `src/main/resources`. The CSS is in `css/chainlock.css`.
`META-INF/services/com.chainlock.rules.Rule` registers detection providers for
Java ServiceLoader. `sample-data` contains logs.csv, secret_plan.txt,
svc_backup_setup.ps1 and generate-logs.ps1. The script evidence is never executed.
Static font files can be placed under `fonts` using the configured filenames.

## Persistence

Default database path is `~/.chainlock/chainlock.db`. Override with the JVM
property `chainlock.db`. The demo copies files under `~/.chainlock/demo/<case-id>`.
A screenshot run uses an isolated temporary database and demo directory.

```mermaid
erDiagram
    cases ||--o{ evidence : contains
    cases ||--o{ events : contains
    cases ||--o{ findings : contains
    cases ||--o{ custody_log : records
    cases ||--o| custody_heads : anchors
    cases ||--o| demo_cases : identifies
    cases ||--o| demo_tamper_backup : restores
    cases {
        integer id PK
        text name
        text description
        text investigator
        text created_at
    }
    evidence {
        integer id PK
        integer case_id FK
        text file_name
        text path
        integer size
        text sha256
        text created
        text modified
        text added_at
        text metadata
        text verification_status
        text note
        integer ioc_flag
    }
    events {
        integer id PK
        integer case_id FK
        text timestamp_utc
        integer event_id
        text source
        text username
        text description
        text raw_line
        text line_hash
        integer ioc_flag
        text note
        text system
    }
    findings {
        integer id PK
        integer case_id FK
        text rule_name
        text severity
        text title
        text summary
        text board_note
        text related_event_ids
        text related_time
        integer related_evidence_id
    }
    custody_log {
        integer id PK
        integer case_id FK
        integer evidence_id
        text action
        text actor
        text timestamp_utc
        text prev_hash
        text entry_hash
    }
    custody_heads {
        integer case_id PK
        integer entry_count
        text head_hash
    }
    demo_cases {
        text demo_key PK
        integer case_id FK
    }
    demo_tamper_backup {
        integer case_id PK
        integer row_id
        text original_actor
        text changed_actor
    }
```

Case deletion cascades to associated records. Event imports are unique on
(case_id, line_hash, timestamp_utc, event_id). Findings retain related event IDs
as comma-separated values and an optional evidence ID. Custody evidence IDs
are nullable for case-level actions. The schema version is tracked with
SQLite's user_version pragma and migrated to version 5.

## Evidence and custody

```mermaid
sequenceDiagram
    actor User
    participant UI as JavaFX Task
    participant E as EvidenceService
    participant F as FileAnalyzer / HashService
    participant C as CustodyService
    participant DB as SQLite
    User->>UI: Add file
    UI->>E: add(case, path, actor)
    E->>F: Read attributes, stream SHA-256, extract Tika metadata
    F-->>E: Path, size, times, hash, metadata
    E->>DB: Begin transaction / insert evidence
    E->>C: Append ADDED in transaction
    C->>DB: Verify chain, insert link, update head
    E->>DB: Commit
    User->>UI: Verify file
    UI->>E: verify(case, evidence, actor)
    E->>F: Stream hash again
    E->>DB: Save PASS or FAIL and VERIFIED link atomically
```

HashService reads files in 64 KiB buffers. Original files are not copied,
moved or modified by registration or verification. FileAnalyzer checks
attributes before and after analysis. Verification returns FAIL for a missing
or unreadable file. The integrity lab first checks the original against the
stored hash, changes one byte in a temporary copy, hashes it and deletes it.
The lab performs no custody writes.

### Custody hash

The genesis previous hash is 64 zero characters. Each entry hashes these
fields in order: case ID, evidence ID or null, action, actor, UTC Instant text,
previous hash. Each non-null field is encoded as its UTF-8 byte length, a
colon, and the field. Null is encoded as `-1:`. SHA-256 produces lowercase hex.

```mermaid
flowchart LR
    G[Genesis: 64 zeroes] --> H1[Hash link 1]
    H1 --> H2[Hash link 2]
    H2 --> H3[Hash link 3]
    H3 --> HEAD[Stored head hash and count]
```

Verification recomputes every link in ID order, checks the previous hash and
compares the final hash and count with the stored head. It returns INTACT or
BROKEN with a one-based first bad index. A broken chain blocks new custody
appends. Demo tools edit the third actor in the registered demo case, save its
original value and restore it conditionally. They do not operate on other cases.

## Log import and analysis

```mermaid
flowchart TD
    CSV[Windows CSV] --> RR[RecordReader preserves quoted newlines]
    RR --> OC[OpenCSV RFC 4180 parser]
    OC --> N[Parse UTC time, account and system]
    N --> H[SHA-256 of raw record]
    H --> E[(Events / deduplication)]
    E --> A[AnalysisService]
    F[(Evidence metadata)] --> A
    A --> D[DetectionEngine / ServiceLoader rules]
    D --> FIND[(Findings)]
    FIND --> B[BoardModelBuilder]
    E --> B
    F --> B
    B --> V[Board cards, strings, detail panel]
```

Raw record text retains original quotes, commas, whitespace and embedded line
endings. The record terminator and leading BOM are excluded from the hash.
Import reports skipped records and duplicate counts. ISO timestamps with
offsets are converted to UTC. Offset-free timestamps are treated as UTC.
English and French account headings are recognized, with an ordered-label
fallback. Machine accounts remain stored and are excluded by detection.

| Rule | Condition | Severity |
| --- | --- | --- |
| BruteForceRule | At least five 4625 failures for one user within ten minutes followed by a 4624 | HIGH |
| OffHoursRule | 4624 outside 08:00–18:00 UTC | MEDIUM |
| NewAccountRule | 4720 with an extracted account | MEDIUM |
| SuspiciousFileRule | File modified within 15 minutes after a successful login preceded by failed logins for that user | HIGH |

Rules implement `evaluate(events, evidence)`. Add a provider to the ServiceLoader
resource to extend the engine. Analysis replaces the case's stored findings.
BoardModelBuilder collapses failed logins into one card and orders cards by time.
The Board supports selection, raw logs, hash copying, notes, IOC flags, zoom,
pan and replay. Replay uses one second per displayed minute between cards,
with a minimum one-second connection and a Stop control.

## Screens and reports

- **Board** shows the timeline, verified record hashes, notes and selected details.
- **Evidence** shows counts, sizes, timestamps, fingerprints, verification,
  metadata, custody history and the temporary-copy integrity lab.
- **Chain** shows interlocked links, verification states, the selected link's
  payload, SHA-256 output, previous hash and the custody log.
- **PDF export** uses OpenPDF for case details, evidence hashes, key events,
  findings, custody status and log, notes and a conclusion. A successful export
  appends EXPORTED. Existing files are never overwritten. A broken chain prevents
  the append and the new report is removed.
- **Demo** creates or reuses a registered case, copies three bundled evidence
  files, imports 128 events, records additions and verifications, and records an
  explicitly simulated export. It then runs normal analysis.
- **Screenshot mode** loads an isolated demo and snapshots Board, Evidence
  drawer, integrity lab, Chain intact, sealing diagram and Chain broken states.

## Trust boundaries and limitations

- Evidence hashes establish whether bytes match the recorded fingerprint.
  The app does not prove the origin or truth of a file or log.
- The custody chain and its anchor are stored in the same local database.
  Someone able to rewrite the entire database and recompute all hashes can
  defeat it. There is no external timestamp authority or digital signature.
- Detection is rule-based and can produce false positives. Timing alone cannot
  establish that a user edited a file. UTC working hours are fixed.
- Account extraction supports English and French labels. Other locales may
  produce empty or uncertain names. Ambiguous slash dates prefer US order.
- An unterminated quoted CSV field can consume the rest of the file as one
  malformed record. The importer reports it.
- The local database contains potentially sensitive logs and paths. Protect
  the user account, database, evidence files and exported reports accordingly.
- The PDF is unsigned. The export records the chain state before its own
  EXPORTED entry. Fonts fall back to system fonts when TTF files are absent.

## Build, run and verify

Java 21 and Maven are required. From the project root:

```powershell
mvn test
mvn javafx:run
mvn package
java -jar target/chainlock-1.0.0.jar
mvn javafx:run "-Djavafx.args=--screenshot screenshots"
```

The workspace also has a local Maven installation if needed:

```powershell
.\.tools\apache-maven-3.9.9\bin\mvn.cmd "-Dmaven.repo.local=.m2repo" test
```

JUnit tests cover database persistence, hash vectors, evidence verification,
chain edits/insertion/deletion, import edge cases, demo idempotence, rules,
Board ordering and deltas, integrity lab, tamper/restore and PDF export.
Maven tests and the packaged JAR screenshot launch were verified on Windows.

## Extension points

Add a Rule implementation and register it through ServiceLoader for new
detections. Add a versioned migration in Database for schema changes and keep
DAO access parameterized. New UI actions should invoke services and use
background Tasks for long work. Potential future work includes Linux auth.log
import, configurable working hours, signed reports and an external chain anchor.

