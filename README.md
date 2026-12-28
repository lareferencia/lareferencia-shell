# LA Referencia Shell

Spring Shell command-line application for LA Referencia platform administration,
maintenance, data loading, indexing, and operational diagnostics.

The base module provides database, repository, dump, and maintenance
commands. Entity commands are contributed by `lareferencia-shell-entity-plugin`
when `lareferencia-shell` is built with a profile that includes that plugin
(`lareferencia`, `rcaap`, or `ibict`).

## Build

Build from the parent repository root (`lareferencia-platform`) with the
project build script:

```bash
./build.sh <profile>
```

Common profiles:

```bash
./build.sh lareferencia
./build.sh ibict
./build.sh rcaap
./build.sh lite
```

Profiles `lareferencia`, `ibict`, and `rcaap` include
`lareferencia-shell-entity-plugin`, so the entity loading and indexing commands
are available in the shell. The `lite` profile builds the base shell without
those entity plugin commands.

The package phase copies the executable shell jar to:

```text
lareferencia-shell/lareferencia-shell.jar
```

## Configuration

By default, the shell reads configuration from `./config` relative to the
current working directory. Use `app.config.dir` to point the shell at another
configuration directory:

```bash
JAVA_OPTS="-Dapp.config.dir=/etc/lrharvester/config" ./lareferencia-shell.jar
```

The main configuration variables are stored in:

```text
lareferencia-shell/config/application.properties
```

Use this file to configure the shell environment, including database
connection, Elasticsearch/OpenSearch, metadata store, indexing, and
optional entity settings. The application expects these values to match the
platform services that the shell will operate on.

## Running Commands

Start an interactive shell:

```bash
./lareferencia-shell.jar
```

With a custom configuration directory:

```bash
JAVA_OPTS="-Dapp.config.dir=/etc/lrharvester/config" ./lareferencia-shell.jar list-networks
```

Inside the interactive shell, use `help` to list available commands and
`help <command>` to inspect command syntax for the built distribution.

## Common Workflows

### Initialize or Upgrade the Database

```bash
database_info
database_migrate
database_info
```

### Create the First Harvester v5 Administrator

Harvester v5 stores local users and repository permissions in PostgreSQL. It does
not create default credentials or import identities from Keycloak or a users file.
Use the same database configuration as the Harvester, apply pending Flyway
migrations, and create the initial administrator from a real interactive terminal:

```text
database_migrate
security-create-admin admin
```

The command prompts for and confirms the password without echoing it. Passwords
must be 12–200 characters; the command stores a BCrypt hash and refuses to run if
an enabled administrator already exists. Do not pass passwords as shell arguments
or seed an initial password in configuration. After this bootstrap, administer
users, service accounts and network grants through the Harvester API/Web UI.
Detailed session, CSRF, token and authorization behavior is documented in
[`../docs/AUTHENTICATION.md`](../docs/AUTHENTICATION.md).

For existing databases, `database_migrate` defaults to
`baselineOnMigrate=true`.

```bash
database_migrate --out-of-order true --baseline-on-migrate true
```

### Load Entity Data from XML

Entity commands require a shell build that includes
`lareferencia-shell-entity-plugin`.

1. Load or update the entity metamodel if needed:

```bash
load_model /data/entities/metamodel.xml
```

2. Dry-run one XML file:

```bash
load_data --path /data/entities/batch_19792.xml --dryRun true
```

3. Load every `.xml` file under a directory:

```bash
load_data --path /data/entities/incoming --dryRun false
```

4. Merge dirty/source entities into final entity tables:

```bash
merge_dirty_entities
```

`load_data` accepts either one XML file or a directory. Directories are scanned
recursively and non-XML files are skipped. After a real load, run
`merge_dirty_entities` before indexing.

### Index Entities

List available indexer beans:

```bash
list-indexers
```

Export the OpenSearch/Elasticsearch mapping generated from an indexing
configuration:

```bash
index-entities-mapping /etc/lrharvester/entity-indexing.xml /tmp/person-mapping.json Person
```

Index all entity types with an indexer bean:

```bash
index-entities /etc/lrharvester/entity-indexing.xml entityIndexerElastic
```

Index only one entity type:

```bash
index-entities /etc/lrharvester/entity-indexing.xml entityIndexerElastic Person
```

Index entities updated since an ISO local date-time:

```bash
index-entities /etc/lrharvester/entity-indexing.xml entityIndexerElastic null null 2026-08-01T00:00:00
```

Index entities from one provenance source. When `provenance` is provided,
`lastUpdate` is ignored:

```bash
index-entities /etc/lrharvester/entity-indexing.xml entityIndexerElastic null brc
```

Tune pagination and worker count:

```bash
index-entities /etc/lrharvester/entity-indexing.xml entityIndexerElastic Person null null 2000 1 4
```

The full argument order is:

```text
index-entities <configFileFullPath> <indexerName> [entityTypeName] [provenance] [lastUpdate] [pageSize] [fromPage] [threadsToRun]
```

Use the literal value `null` to skip optional positional arguments before later
arguments.

### Mark and Remove Deleted Entities

Use `mark_entities_deleted` to set `deleted=true` on final entities, then run
`remove_deleted_entities_from_index` for the main entity index and for each
related index that embeds those entities as nested relations.

See the full guide:
- [Deleted Entities and Index Cleanup](docs/deleted-entities-index-cleanup.en.md)

### Export Metadata for External Enrichment

Use source acronyms to export original or processed LGK metadata with a record
mapping index, provenance manifest and configurable JSON projections. The
maintained profiles live in [`config/exports/`](config/exports/README.md); copy
them to `exports/` inside the installation configuration directory:

```text
export-metadata --network RCAAP --variant processed --format jsonl --mapping /config/exports/publications-v1.json --max-records 10000 --max-bytes 128MiB --output /exports
export-mapping-list
export-mapping-validate --mapping /config/exports/publications-v1.json
export-metadata-preview --network RCAAP --mapping /config/exports/publications-v1.json --limit 5
```

With `--since-export /exports/exp-previous`, the data files contain only new
and updated records. Use the same networks, variant, validity filter and
mapping as the previous complete package. Check `inventory.sqlite` for removals
even if the export wrote no data parts. See the [incremental export guide](docs/metadata-export.es.md#exportación-incremental).

Pass the completed `exp-…` directory to the installed Python commands for
rights, enrichment or embeddings. [Processing workflows](https://github.com/LA-Referencia-IOI/lareferencia-metadata-tools).

Supports XML, JSON and JSONL, gzip, per-source or combined partitions, and batches
limited by records and uncompressed UTF-8 bytes. See the
[metadata export guide](../docs/METADATA_EXPORT.md) and the
[detailed exchange format](../docs/METADATA_EXCHANGE_FORMAT.md).

### Export LGK Data

Export a SQLite mapping of `ACRONYM_recordId` to OAI identifiers for all
networks:

```bash
export-all-lgk-identifiers-mapping /exports/lgk-identifiers.sqlite --overwrite true
```

Export gzipped original metadata XML for all networks:

```bash
export-all-lgk-metadata /exports/lgk-metadata --overwrite true
```

Export only one network:

```bash
export-all-lgk-metadata /exports/lgk-metadata 42 true
```

## Command Reference

### Database

| Command | Arguments and options | Description |
| --- | --- | --- |
| `database_info` | none | Show Flyway migration state. |
| `database_migrate` | `[--out-of-order <true\|false>] [--baseline-on-migrate <true\|false>]` | Apply pending database migrations. Defaults: `outOfOrder=false`, `baselineOnMigrate=true`. |
| `database_repair` | none | Repair Flyway schema history metadata. |
| `database_clean` | `[--confirm <true\|false>]` | Delete all database objects managed by Flyway only when `confirm=true`; otherwise logs a warning. |

### Repository and Snapshot Operations

| Command | Arguments and options | Description |
| --- | --- | --- |
| `list-networks` | none | List networks/repositories with ID, acronym, name, and publication flag. |
| `list-snapshots` | `<networkId> [includeDeleted]` | List snapshots for a network. Default `includeDeleted=false`. |
| `networks-table-dump` | `<excelFileFullPath>` | Export sources, tags and action policies in the Admin XLSX format. |
| `networks-table-update` | `<excelFileFullPath>` | Back up all sources to `<excelFileFullPath>.backup.xlsx`, validate the workbook and upsert sources by acronym. |

### Source spreadsheets

Run these commands from the Shell directory with Harvester stopped or the
affected sources idle. Use Admin for live changes that need queue checks or
immediate rescheduling.

```bash
./lareferencia-shell.jar networks-table-dump /tmp/sources.xlsx
# Edit a copy or transfer the workbook to the destination.
./lareferencia-shell.jar networks-table-update /tmp/sources.xlsx
```

In `config/application.properties.d/05-harvester.properties`, match the
destination Harvester settings before importing or exporting.

```properties
workflow.engine=legacy
api-v5.attribute-profiles-location=file:../lareferencia-lrharvester-app/config/attribute-profiles
```

Use `flowable` for a Flowable installation. This setting selects stored policies
without starting an engine. If the Harvester directory is elsewhere, point the
profile location at its installed JSON directory, for example
`file:/etc/lrharvester/attribute-profiles`. Install the referenced profiles,
validators, transformers and action catalogue in the destination first.
An unknown action fails validation. The workbook carries no engine identifier.

Both commands use Admin's 21-column `Fuentes` sheet. The update command writes
a backup in the same format, validates every row and applies the changes in one
transaction. It preserves policies and tags omitted by older 19-column exports.
These files cannot restore missing policies on a new source. Review the initial
schedule before starting Harvester. A present but empty `tagsJson` clears tags.
An empty `actionsJson` leaves policies alone.

**Upgrade from older Shell versions.** A blank or missing `published` now means
`false`. Use explicit `true` or `false`. Blank metadata prefix and storage schema
default to `oai_dc` and `xoai`. Invalid profiles, action settings and publication
flags must be corrected before import. Shell does not notify a running Harvester
of cron changes. Reschedule affected sources in Admin or restart Harvester.

### Validators and Transformers

| Command | Arguments and options | Description |
| --- | --- | --- |
| `list-validators` | none | Print validator IDs and names. |
| `list-transformers` | none | Print transformer IDs and names. |
| `migrate-validators` | `[--dry-run <true\|false>]` | Replace legacy v4 validator package references with v5 package references. |
| `migrate-transformers` | `[--dry-run <true\|false>]` | Replace legacy v4 transformer package references with v5 package references. |
| `export-validator` | `--id <validatorId> --filename <path>` | Export one validator as JSON. |
| `import-validator` | `--filename <path> [--migrate <true\|false>]` | Import a validator JSON file. `--migrate true` rewrites legacy package references before import. |
| `export-transformer` | `--id <transformerId> --filename <path>` | Export one transformer as JSON. |
| `import-transformer` | `--filename <path> [--migrate <true\|false>]` | Import a transformer JSON file. `--migrate true` rewrites legacy package references before import. |

### Dumps and Exports

| Command | Arguments and options | Description |
| --- | --- | --- |
| `export-metadata` | `--network <acronym> / --networks <list> / --all-networks; --output <directory>` | Export traceable LGK packages; use `help export-metadata` for formats, mappings and batch options. |
| `export-mapping-list` | `[--directory <path>]` | List mapping profiles under `<config>/exports` or another directory. |
| `export-mapping-validate` | `--mapping <path>` | Validate a versioned XOAI mapping. |
| `export-metadata-preview` | `--network <acronym> --mapping <path> [--variant processed] [--limit 5]` | Preview mapped records without creating a package. |
| `export-all-lgk-identifiers-mapping` | `<sqliteFilePath> [overwrite]` | Export LGK identifier mapping for all networks into one SQLite file. Default `overwrite=false`. |
| `export-all-lgk-metadata` | `<outputDirectory> [networkId] [overwrite]` | Export LGK original metadata to `.xml.gz` files. If `networkId` is omitted, all networks are exported. Default `overwrite=false`. |

### Maintenance

| Command | Arguments and options | Description |
| --- | --- | --- |
| `clean-orphan-metadata` | `--networkId <id> [--dryRun <true/false>]` | Preview unreferenced XML. Only an explicit `--dryRun false` deletes a bounded batch. |

Run snapshot cleanup first and wait for it to finish. Keep the network idle while inspecting and removing XML. For example, `clean-orphan-metadata --networkId 42` previews the impact on network 42. Check the protected snapshot IDs before running `clean-orphan-metadata --networkId 42 --dryRun false`.

The command protects original and processed XML from the last valid and last harvested snapshots. Missing required catalogs or an empty reference set stop the operation. A deletion run scans up to 5,000,000 entries and deletes up to 1,000,000 candidates. Check both limit flags. Earlier deletions remain in effect after interruption.

**Script migration.** Replace positional arguments and `--snapshotId` with the actual network ID. Omitting `--dryRun` now previews the operation.

### OpenAIRE Broker

| Command | Arguments and options | Description |
| --- | --- | --- |
| `download_broker_events` | `<networkId> <opendoarId>` | Experimental command that downloads OpenAIRE Broker events and stores them for the network. Existing events for that network are deleted first. |

### Entity Metamodel

Provided by `lareferencia-shell-entity-plugin`.

| Command | Arguments and options | Description |
| --- | --- | --- |
| `load_model` | `<filename>` | Load and persist the entity-relation metamodel from XML. |
| `save_model` | `<filename>` | Export the current DB metamodel to XML. |

### Entity Data

Provided by `lareferencia-shell-entity-plugin`.

| Command | Arguments and options | Description |
| --- | --- | --- |
| `load_data` | `--path <file-or-directory> [--dryRun <true\|false>] [--doProfile <true\|false>] [--threadsToRun <n>]` | Load entity-relation XML data. Directories are scanned recursively. Default `dryRun=false`. `threadsToRun` is deprecated and ignored. |
| `merge_dirty_entities` | none | Consolidate loaded source/dirty entity data into final entity and relation tables. |
| `mark_entities_deleted` | `--path <uuid-file>` | Mark listed final entities as deleted. |
| `set_entities_deleted` | `--path <uuid-file> [--deleted <true\|false>]` | Set the deleted flag for listed final entities. Default `deleted=true`. |
| `remove_deleted_entities_from_index` | `--indexName <index> --entity <entity-type> [--pageSize <n>] [--timeoutSeconds <n>] [--relationFields <fields>]` | Delete root documents for deleted entities and remove nested deleted-entity references from one OpenSearch/Elasticsearch index. `--entity` selects the entity type whose deleted UUIDs are cleaned. Default `pageSize=1000`. Use `--relationFields journal` to restrict cleanup to references stored under `journal.id`. |

### Entity Indexing

Provided by `lareferencia-shell-entity-plugin`.

| Command | Arguments and options | Description |
| --- | --- | --- |
| `list-indexers` | none | List available `IEntityIndexer` bean names. |
| `list-indexing-filters` | none | List available indexing filter bean names. |
| `index-entities-mapping` | `<configFileFullPath> [outputFileFullPath] [entityTypeName]` | Export OpenSearch/Elasticsearch JSON mappings from an entity indexing config. Use `null` to omit optional arguments. |
| `transform-jena-tdb-to-xml` | `--path <tdb-path>` | Export the default graph from a Jena TDB2 dataset to `<path>.xml`. |
| `index-entities` | `<configFileFullPath> <indexerName> [entityTypeName] [provenance] [lastUpdate] [pageSize] [fromPage] [threadsToRun]` | Index entities using an indexer bean. Defaults: `entityTypeName=null`, `provenance=null`, `lastUpdate=null`, `pageSize=1000`, `fromPage=1`, `threadsToRun=0`. `lastUpdate` format is `yyyy-MM-ddTHH:mm:ss`. |
| `index-entities-solr` | `<configFileFullPath> <entityTypeName> [provenance] [pageSize]` | Convenience wrapper that indexes with `entityIndexerSolr`. Defaults: `provenance=none`, `pageSize=1000`. |

## lareferencia-shell guides

Entity loading and indexing guides:

- [English](docs/entity-loading-indexing-guide.en.md)
- [Espanol](docs/guia-carga-indexacion.es.md)
- [Portugues](docs/guia-carga-indexacao.pt.md)
- [Deleted Entities and Index Cleanup](docs/deleted-entities-index-cleanup.en.md)
- [Original vs Complementary Entity Loads](docs/original-vs-complementary-entity-load.en.md)

## Notes and Safety

- Prefer `database_info` before and after migrations.
- Run `load_data --dryRun true` before large entity loads.
- Run `merge_dirty_entities` after successful entity loads and before indexing.
- Run `list-indexers` in the target environment before choosing an indexer bean.
- Use `database_clean --confirm true` only on disposable environments; it deletes
  Flyway-managed database objects.
- Use `help <command>` in the built shell to verify exact generated option names
  for your Spring Shell version.

## License

Licensed under the GNU Affero General Public License v3.0 (AGPL-3.0).
See [LICENSE.txt](../LICENSE.txt) for complete terms.

## Support

Email: soporte@lareferencia.redclara.net

---

LA Referencia - Red Latinoamericana y de Espana de Ciencia Abierta
Part of the LA Referencia Platform; Maven version inherited from `lareferencia-parent`.
