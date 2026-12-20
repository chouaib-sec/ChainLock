# Windows CSV import

Import UTF-8 CSV with TimeCreated, Id and Message headers. ProviderName and
MachineName are optional. Header matching is case-insensitive and column order
does not matter. Extra columns are retained in the raw record.

## Raw record and hash

The importer decodes UTF-8 and consumes a leading BOM. A quote at the start of
a field opens a quoted field. Inside it, doubled quotes are retained and do not
close the field. CR and LF inside quoted fields are retained exactly as decoded.
Outside quotes, CRLF, LF or CR ends the record and is excluded from raw_line.
The stored raw_line therefore retains the original field order, quotes,
escaping, whitespace and embedded line endings. It is not reserialized from
parsed fields. line_hash is the lowercase SHA-256 hex digest of the UTF-8
encoding of that string, without a BOM or record terminator. OpenCSV parses
each complete record with its RFC 4180 parser.

Blank records are ignored. Invalid records are counted with up to five
diagnostics. An unterminated quoted field at end of file is reported as one
invalid record. A missing or invalid header prevents the import.

## Dates and accounts

ISO timestamps with offsets are converted to UTC. Offset-free timestamps
are interpreted as UTC. Slash dates try US order first, then day/month order.
Export UTC timestamps with the bundled PowerShell script to avoid ambiguity.

Account extraction recognizes English and French Windows message headings for
events 4624, 4625 and 4720, including Account Name and Nom du compte.
For unrecognized sections it uses the ordered account-name labels it can
recognize, excluding blank, dash and machine-account values. Other languages
with different account-name labels may leave the username empty. Domain labels
such as Compte de domaine and Domaine du compte are not treated as usernames.
Machine
accounts ending in $ remain stored and are identified by
`LogEvent.isMachineAccount()` for detection to exclude. MachineName is used
for the system field when available.

Re-imports deduplicate by case, line hash, UTC timestamp and event ID.
The import is transactional. The demo reuses its registered case and evidence.
