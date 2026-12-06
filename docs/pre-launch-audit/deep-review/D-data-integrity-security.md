# Farmoon data integrity and security review

**Decision, 5 December 2026. Hold the offline pilot and cloud launch.** Two independent arithmetic paths can misstate what the driver sees. The current Android encoder also produces a valid one-vehicle file that the server refuses. Physical acceptance of the shipping package is open. The reported migration defect needs a narrower description. Upgrades preserved existing reminder triggers in every tested path. Some historical test fixtures never had them.

| Finding | Classification | Release impact |
|---|---|---|
| D1. Intervening fuel disappears from both consumption metrics | Verified defect | Offline and cloud |
| D2. History month total wraps for valid integer amounts | Verified defect | Offline and cloud |
| D3. Reminder guards absent after upgrading an unguarded fixture | Verified fixture defect and conditional database weakness. Installed prevalence is an evidence gap | Establish historical provenance before accepting migrations |
| D4. Tested signed upgrade and current package differ | Evidence gap for current release. Package identity difference verified | Offline and cloud |
| D5. Server rejects the current one-vehicle export | Verified defect | Cloud |
| D6. A backup can promise an insurance reminder it cannot deliver | Verified semantic validation defect for inconsistent snapshots | Local and cloud restore |
| Delivery markers, stale edits, export interruption, recovery limits and disclosure | Suspected defects or design risks as detailed below | Apply the scenario-specific gates |

## Scope and evidence

Audited the dirty working tree over commit `e66b817`, including untracked Room schema 7 (SHA-256 `bbd4f05f3194dea9a1a76dd003fc0c136136ae61691245c919a0a3feb4b3b4f5`). The tracked binary diff SHA-256 was `97b23e24f074d63b1b6c3fb5f72dd0d732aefa19496a40f215ed5b5da85482b9`. Kotlin paths below start at `app/src/main/java/org/unishiasy/vehiclelog`. The appendix contains the actual independent probes. They compile the working sources, replay the migration SQL against populated in-memory databases, and run interruption tests in a new temporary directory. The only historical data file used was the repository's explicitly synthetic signed M4 export fixture. No driver database, signing key, live account or connected phone was opened.

The isolated PostgreSQL suite passed **26 of 26** using Node 26.13.1. The first sandboxed attempt could not bind the private socket. The permitted rerun initialized and stopped a new cluster. The Kotlin probes used Android's production domain and codec code on the host JVM. SQLite 3.54.1 exercised the SQL layer. Neither constitutes an Android installation. The existing QA ledger separately reports three failures among 183 JVM tests and 20 among 99 instrumentation cases on API 35. These are historical results. This review did not rerun those suites or sign an APK. [QA ledger](../06-qa-reliability-audit.md)

## Blocking findings

### D1. Partial fills and missing boundaries undercount consumption

**Reproduce.** One vehicle starts full at 1,000 km. Add 10 L partial, with no odometer, then 10 L full at 1,200 km. Expected 20 L over 200 km, or **10 L/100 km**. Actual average and interval both returned **5.0**. Removing the partial did not change the result. Editing the closing purchase to 20 L yielded 10.0 instead of 15.0. Marking the middle purchase full while leaving its odometer absent still yielded 5.0. Reversing the input list and adding a lone full fill on another vehicle left the result unchanged.

**Cause.** Both methods of `domain/FuelConsumptionCalculator.kt` discard partial fills and missing-odometer rows before pairing adjacent remaining readings. Sorting by kilometers can manufacture a plausible interval from reversed chronology. An additional fill at the same endpoint produced the same 5.0 in the tested ordering. The zero-distance pair is skipped, so an ambiguous endpoint can silently affect which volume counts. Home consumes the weighted average. Persisted purchase amounts are separate.

**Correction and regression.** Build closed intervals once per vehicle in event order, exclude the opening purchase, include all known purchases through the closing full tank, and weight the summary by total distance. Define tie handling for known minutes and unknown times. Withhold an interval if its ordering or distance is indeterminate. A full with no odometer still contributes purchased fuel if it lies unambiguously between usable endpoints. A completely unlogged fill cannot be inferred. Add explicit gap handling if the product promises reliability across missed purchases. Test the cases above, two unequal distances, no closing full, equal and decreasing mileage, a partial with mileage, two vehicles each with complete intervals, and editing, moving or deleting an endpoint. Check both APIs and the displayed result. Use checked or wide accumulators for summed mL and km.

### D2. History loses an exact monthly expense total

**Reproduce.** In one vehicle and one Jalali month, use two priced rows of 9,223,372,036,854,775,807 rials and 1 rial. Both individual values fit the supported storage type. Expected **9,223,372,036,854,775,808 rials**. The report produced that exact value. History grouped the same amounts as **−9,223,372,036,854,775,808**. The negative result fails the positive-summary branch and suppresses the month subtotal. Other wraps can yield a smaller positive subtotal.

**Cause and correction.** `ui/ledger/HistoryFilterState.kt` sums a list of Long values. `LedgerScreen.kt` formats only positive totals. `data/MonthlyReporting.kt` already accumulates using BigInteger. Use that representation and `Money.formatTomanTotal` on the filtered History rows. Preserve the difference between an unpriced service and a priced row. Regression should compare filtered and unfiltered subtotals to the exact sum of their included rows at Long.MAX_VALUE, one above it, and multiple wraps. Include fractional toman, a null-priced repair, another vehicle and a second month.

### D3. Migration trigger behavior depends on the starting database

**Reproduce.** Build v4 from its exported entity/index SQL, seed a vehicle and reminder, run 4→5→6→7, then insert an active reminder with both due fields null. Expected SQLite rejection. Actual insert succeeded. Repeat after installing both production guards in the seed. The same insert failed and both triggers remained. Every chain beginning at v1, v2 or v3 installed both at 3→4. Guarded v4, v5, v6 and fresh guarded v7 retained two. Unguarded v4–v7 retained zero. Existing seeded rows matched column-for-column over their original columns. Foreign-key and integrity checks passed even for the unguarded cases.

**Cause.** Room's exported schema lacks callback-defined triggers. The instrumentation fixture reconstructs tables, indices and setup queries. Production installs guards on fresh creation and at 3→4. The later ALTERs neither remove nor recreate them. The signed historical emulator exercise also recorded both guards after 3→4. There is no demonstrated case here of a guarded install losing its triggers. [Migration fixture](../../../app/src/androidTest/java/org/unishiasy/vehiclelog/data/local/LedgerMigrationTest.kt) · [Historical evidence](../../delivery/ANDROID_RELEASE.md)

**Correction and regression.** Construct fixtures using the historical creation paths and separately retain a deliberately unguarded test. On a supported deployed origin that lacks guards, introduce an idempotent repair which first reports inconsistent existing rows and preserves them for recovery. Trigger creation alone does not validate old rows. Compare behavior on INSERT and UPDATE for no threshold, two thresholds, invalid date, negative distance and unknown state. Test supported chains, fresh create, reopen and failed migration rollback at the Room layer.

### D4. Current signed physical upgrade has no matching evidence

**Reproduce the evidence check.** Compare `app/build.gradle.kts`, the release ledger's package column, and the Redmi physical record. Expected an installed, signed predecessor and final candidate with matching package, signer continuity, increasing version code and a preserved synthetic ledger. Actual physical evidence covers **org.amirariana.vehiclelog M4→RC5**, Redmi Note 9S, Android 12/API 31, offline cold launch and visible fixture totals. The separate populated M3→M4 physical exercise remains open. Current source uses **org.mewlog.vehiclelog**, code 6 by default, Room 7. The documented unsigned 0.4.0 code-6 build used Room 6. Version code alone cannot identify the tested bytes. [Release evidence](../../delivery/ANDROID_RELEASE.md)

**Consequence and acceptance.** The old package and Farmoon have separate private storage. A same-signer install of the new ID cannot upgrade the old ID's ledger in place. Rehearse manual export in the old package and restore in a fresh new package without removing the original. For each supported same-ID signed predecessor, exercise an actual in-place update on disposable physical hardware. If this is the first signed Farmoon build, document that fact and test the cross-package transfer plus a separately labeled same-ID upgrade rehearsal. Record build inputs, APK hashes, signer certificates, versions, device/OS, offline reboot, counts, IDs, field values, relations, reminders and both UI totals. No install failure or physical loss was observed in this review.

### D5. Current Android backup and server snapshot-v1 disagree

**Reproduce.** Encode one valid synthetic car with no entries, reminders or readings using `BackupCodec.encode`. Feed the exact bytes to `server/src/snapshot-codec.ts:snapshotProblem`. Expected acceptance. Actual **snapshot_invalid**. Removing only the null `tankCapacityMl` key from this fixture made it pass. The signed synthetic M4 fixture passed both the server validator and current Android decoder. The server upload path maps invalid snapshots to HTTP 422. This probe exercised the validator directly. The separate HTTP suite used older compatible fixtures.

**Cause and regression.** The server enforces M4 key sets. Android emits optional and default-valued additions under the same version, including station, full-tank, time and policy metadata. Dropping populated fields to gain acceptance would lose data. Specify version negotiation or explicit backwards-compatible field rules. Exercise actual Android exports for an empty ledger, a single car, and a populated ledger with insurer, full-tank, minute, Long.MAX_VALUE and linked reading. Require authenticated PUT, acknowledged digest/revision, exact-byte GET and value-equal restore into empty Room. Keep old exports readable and reject unsupported versions without replacing the acknowledged copy.

### D6. Restore accepts an enabled policy reminder with no corresponding row

**Reproduce.** Use a valid insurance entry with type body, a future expiry and `policyReminder=true`, and an empty reminders array. Encode and decode with the production Android codec. Both succeeded. The insurer round-tripped. Expected a validation failure or an explicit reconciliation result. Actual decoded state still promised a reminder and contained no reminder to schedule. Ordinary creation generates a deterministic reminder ID. Restore inserts decoded rows directly. An ordinary edit preserving type, expiry, vehicle and flag takes the early return in `LedgerRepository.syncPolicyReminder` and cannot recreate the missing row.

**Impact and correction.** This establishes acceptance of a structurally valid but inconsistent file. It does not establish that ordinary atomic creation produced one. Validate the required ID/vehicle association for enabled policy entries before insertion. Specify how legitimate completion, cancellation and user-edited reminders round-trip. Reject or explicitly present a repair for a missing/misbound row without reactivating completed reminders. Test missing and wrong-owner rows, valid active/completed/canceled rows, legacy entries without policy metadata, and failure with an untouched empty target. Include the same invariants in the future cloud contract.

## Additional integrity and security results

| Area | Evidence and residual risk |
|---|---|
| Monetary input and reporting | Persian input for the maximum signed rial value parsed exactly. A 2.5-rial fuel cost rounded half-even to 2. Money uses decimal arithmetic and exact conversion at the storage boundary. The monthly report groups by selected vehicle, Jalali month and category, counts null-priced rows separately and exposes unassignable dates. The trip calculator uses floating-point estimates rounded in toman. Its estimates are separate from persisted expenses. |
| Civil dates | All 72,684 supported Gregorian days round-tripped through the production Jalali formatter/parser. 1403/12/30 mapped to 2025-03-20, 1404/01/01 to 2025-03-21, and 1404/12/30 was rejected. This tests bijection and selected anchors. Both directions use the same leap table, so it cannot certify the entire table's external accuracy. Draft defaults use Asia/Tehran and month addition clamps the target day. Include a UTC-to-Tehran midnight crossover and end-of-range month arithmetic in candidate checks. |
| Odometer and historical changes | Repository transactions check maximum earlier-day and minimum later-day mileage, excluding the edited reading. Same-day ties are allowed and current mileage is the latest day's maximum. Event minute does not participate in the bounds. Regress two same-day times with decreasing values and decide how to show an ambiguous interval. Cross-vehicle moves with a retained linked reading require confirmation. Entry deletion cascades to its linked reading. A missing purchase or two separately keyed duplicate purchases cannot be distinguished reliably by amount/date alone. |
| Concurrent edits | Same stable ID, timestamp, payload and reading are replay-safe on create. Conflicting reuse is rejected. History edits update by ID with no expected revision. **Design risk:** two stale editors can both save and the later write replaces the earlier fields. A Room transaction prevents torn entries but cannot detect stale intent. Regress two drafts of one entry in separate editors, plus a reading move while another changes its bounds. Consider a compare-and-set revision if multiple editors are supported. |
| Referential integrity | Foreign keys restrict deletion of occupied vehicles. A unique index allows at most one linked reading per entry. Separate FKs on reading.vehicleId and reading.entryId do not enforce equality with the entry's vehicle or day. Repository and backup validation enforce both. Direct SQL bypass is a defense-in-depth risk, without evidence of an external write route. Compare semantic joins as well as PRAGMA checks after migration. No destructive migration fallback in AppContainer. |
| Restore interruption and concurrent capture | BackupRepository captures all collections in one transaction. Restore bounds bytes, validates before writes, rechecks all four tables for emptiness inside the transaction, then inserts parents first. A synthetic host WAL test killed a writer after inserting the first parent. Reopen showed zero committed rows. A competing writer was blocked and its retry saw the committed winner. A reader retained a stable snapshot across another connection's commit. These are storage-engine controls. Device process death between commit and notification cleanup remains an evidence gap. |
| Manual backup failure and capacity | The production decoder rejected a file truncated by one byte as MalformedJson. Validation checks canonical UTF-8/fields, UUID uniqueness, ownership, linkage, mileage order and collection limits. The format is readable plaintext with no authenticated origin. A valid-looking edited amount can pass. Export validates before opening the stream, but uses SAF CreateDocument and a provider stream opened with truncating mode. A provider failure after partial output can leave an unusable selected file. Retention of a prior distinct file and provider semantics need device evidence. Row caps are 100 vehicles, 20,000 each of entries/readings and 5,000 reminders, with 4 MiB total. Writes to the ledger can outgrow export capacity. **Design risk:** usable local history can become nonportable. Verify boundary sizes, rescue path and failure messaging before promising lifetime recovery. |
| Process recreation | **Suspected defect:** BackupSettingsViewModel saves an action but not the phase of a consumed picker result. After process death during IO, recreation can leave an action pending with no job or picker result. Test death before result, during write, during restore and after commit; require navigable retry and accurate status without automatic duplicate writes. Home history read failures can also become empty lists. Inject a read failure and require a distinguishable error before accepting any empty-ledger UI as recovery evidence. |
| Reminder recurrence and delivery | Reminder rows model one active date or distance threshold. Finishing a reminder changes its state. Hourly WorkManager reconciliation is recurring work, not generation of a new maintenance reminder. Date delivery requires opt-in and OS permission. Mileage thresholds surface in-app. UI recomputes dates around Tehran midnight. **Suspected defect:** editing commits before delivery-marker removal; updateAndResetDelivery ignores clear failure and reconciliation suppresses IDs marked delivered. Conversely a crash after posting but before marking can repeat a dismissed notification. Test re-dating a delivered reminder with forced marker failure, restart, permission denial/regrant, completion, offline reboot and midnight. Use a durable delivery generation or recoverable pending cleanup. |
| Privacy and Android surface | The retained Farmoon packaged release manifest names the launcher, SystemJobService protected by BIND_JOB_SERVICE, and diagnostics/profile receivers protected by DUMP as exported. It requests notifications, wake lock, network-state inspection, boot completion, foreground service and the app-specific receiver permission. It lacks INTERNET, broad storage and location permissions. MainActivity is the launcher. App-private Room is not application-level encrypted. allowBackup=false and extraction exclusions cover cloud backup and device transfer. The app persists user-selected photo read access. The URI and image bytes are intentionally omitted from backup. The codec probe restored a null photo. A private notification still contains the user-entered title subject to system notification settings. A SAF copy can persist outside app custody, including in a provider's cloud. Persian disclosure should explain both paths. Reinspect the final signed APK. |
| Secrets and signing | Build config gates local cloud to an explicitly enabled debug build. The release script and release procedure keep signer inputs external. A tracked filename scan found no JKS, keystore, P12, PEM or KEY files. This is limited evidence about the working tree; it does not verify remote history, private key custody, CI logs or a final certificate. No credential values were examined. |
| Cloud account and transport | LocalCloudApi uses fixed loopback HTTP, no proxy/redirects and bounded timeouts. KeystoreCloudStore stores bearer, owner, pending bytes and acknowledgement in an AES-GCM AtomicFile in noBackupFilesDir, with committed-byte verification. CloudRepository checks session/owner binding and downloaded digest. Server code derives ownership from the bearer, checks authorization under lock, scopes snapshots/receipts by owner, uses Argon2id for password verification and opaque random session tokens. The fresh suite exercised competing redemption/recovery, session revocation, account isolation, rate limits, exact Int64 bytes, same-base concurrency, lost acknowledgement and receipt-write rollback. No remote endpoint or production infrastructure was tested. |
| Cloud privacy and lifecycle | Remote storage contains readable ledger payloads for the service, including notes, mileage and insurance metadata. An acknowledgement refers to a revision of one snapshot. Later local writes require a new upload. Request-driven expiry cleanup, operations backups, deletion, key rotation, TLS termination, access logging and recovery after infrastructure loss require production evidence. App-level digest checks cannot establish operator trust or erase copies held by SAF providers. |

## Mandatory release gates

**Offline-only closed pilot.** Every item requires evidence for the identified candidate. A public offline launch additionally requires an approved product-scope change if operational cloud recovery remains in the public scope. [Public-scope decision](../07-business-release-audit.md)

1. Correct D1 or suppress unreliable consumption. Correct D2 and D6. Pass the stated regression vectors with actual repository saves, history edits, Persian rendering, export and restore. Verify the supported lifetime ledger can be recovered or establish an explicit supported bound and usable exit path.
2. Run populated Room v1–v6→v7 and fresh v7 checks, including historically guarded seeds, failure/reopen, retained identifiers, all fields, semantic relationships, trigger definitions and invalid INSERT/UPDATE rejection. Review the unguarded case with signed historical provenance. Resolve the outstanding JVM and instrumentation failures and record build, emulator and physical results separately.
3. Satisfy D4 for the declared installation paths. On disposable physical hardware with synthetic ledgers, complete migration or cross-package transfer, reboot offline, verify reports and exercise actual SAF export/empty-target restore. Confirm populated-target refusal, corrupt/truncated-file refusal, recovery after process kill, prior backup retention and immunity to a concurrent save. Compare exact canonical business rows before and after, documenting the intentional photo exclusion.
4. Verify reminder re-edit, marker failure, denied permission and restart behavior. Verify IO errors preserve records and remain distinguishable from a genuinely empty ledger. Require a recoverable path for every interrupted operation.
5. Inspect the signed candidate for signer/ID/version continuity, offline permissions, exported components, backup exclusions, nondebuggable state and disabled cloud. Record device/OS, APK and signer SHA-256, commands, results and unresolved exceptions. Review Persian privacy text against the actual export, photo and notification behavior.

**Cloud-enabled pilot or launch.** All offline gates apply. Keep real data and external deployment on hold until the following are satisfied.

1. Pass D5 using shipping client bytes, the intended server version and empty Room restore. Cover legacy files, new insurance metadata, capacity limits, full Int64 precision, corrupt bytes and unknown versions. Demonstrate exact lossless recovery of the last acknowledged revision and safe handling of a newer unacknowledged local edit.
2. On isolated staging, verify account A/B separation for metadata, GET, PUT, retries and receipts. Race logout, expiry, recovery, same-revision writes, account switch and restore. Inject acknowledgement loss and database/Keystore failure. Require unchanged last good revision, one winning commit and visible recovery state after restart.
3. Demonstrate authenticated HTTPS, endpoint configuration, service/database least privilege, encrypted storage and operational backups, secret rotation and redacted logs. Restore a synthetic service backup and verify revision ownership and expiry. Exercise account deletion, purge of expired snapshots without a subsequent user request, and retention/deletion across operational backups.
4. Approve the cloud scope, Persian consent, support/recovery path, retention policy and operating ownership. Release builds currently disable the feature. Run the entire end-to-end suite on the exact signed cloud-enabled candidate and record hashes. Local loopback tests establish no deployment authorization.

## Reproducibility appendix

From the repository root, save the following labeled code blocks into a new temporary directory. They require the locally cached Kotlin/Room/serialization JARs, Android Studio Kotlin compiler, Python with SQLite, and Node 26. The SQL probe extracts migration statements and trigger definitions directly from the sources. It compares all originally seeded fields and tests guard behavior. It does not execute Room's identity-hash machinery. The interruption probe uses a minimal two-table schema to isolate transaction behavior.

**Probe.kt**

```kotlin
package probe
import org.unishiasy.vehiclelog.data.*
import org.unishiasy.vehiclelog.data.backup.*
import org.unishiasy.vehiclelog.data.local.*
import org.unishiasy.vehiclelog.domain.*
import org.unishiasy.vehiclelog.ui.ledger.*
import java.io.File
import java.time.*
fun main(args:Array<String>){
 val id="00000000-0000-0000-0000-000000000001"
 val row=HistoryEntry("a",id,"fuel","2025-03-21",0,null,Long.MAX_VALUE,10000,1000,isFullTank=true)
 val rows=listOf(row,row.copy(id="b",linkedOdometerKm=null,isFullTank=false,amountRials=1),row.copy(id="c",linkedOdometerKm=1200,amountRials=null))
 println("fuel="+FuelConsumptionCalculator.calculateAverageL100Km(rows)+" intervals="+FuelConsumptionCalculator.calculateIntervals(rows))
 for((name,fixture) in mapOf("reordered" to rows.reversed(),"deleted partial" to listOf(rows.first(),rows.last()),"edited closing" to listOf(rows.first(),rows[1],rows.last().copy(fuelVolumeMl=20000)), "duplicate distance" to (rows+row.copy(id="d",linkedOdometerKm=1200,fuelVolumeMl=5000)), "missing middle full km" to listOf(row,rows[1].copy(isFullTank=true),rows.last()), "other vehicle" to (rows+row.copy(vehicleId="other",linkedOdometerKm=5000)))) println(name+"="+FuelConsumptionCalculator.calculateAverageL100Km(fixture))
 println("history="+filterAndGroupHistory(rows,HistoryFilterState(),emptyMap(),"other").single().totalRials)
 val e=EntryEntity(id,id,"insurance","2025-03-21",0,null,Long.MAX_VALUE,null,policyType="body",policyReminder=true,policyExpiresOn="2026-03-21",policyInsurer="Sample")
 println("monthly="+calculateMonthlyReport(id,listOf(e,e.copy(id="b",amountRials=1))).months.single().totals)
 var days=0; var date=LocalDate.of(1921,3,21)
 while(true){val j=JalaliDates.formatJalaliInput(date.toString())?:break; check(JalaliDates.parseJalali(j)==date.toString()); days++; date=date.plusDays(1)}
 println("dates="+days+" anchors="+listOf("1403/12/30","1404/1/1","1404/12/30").map(JalaliDates::parseJalali))
 println("money="+Money.parseToman("۹۲۲۳۳۷۲۰۳۶۸۵۴۷۷۵۸۰٫۷")+" half="+Money.calculateFuelCost(5,500))
 val snap=BackupSnapshot(Instant.EPOCH,listOf(VehicleEntity(id,"car","Sample",photoUri="content://sample/photo")),listOf(e))
 val bytes=(BackupCodec.encode(snap) as BackupResult.Success).value
 File(args[0]).writeBytes((BackupCodec.encode(snap.copy(entries=emptyList())) as BackupResult.Success).value)
 val back=(BackupCodec.decode(bytes) as BackupResult.Success).value
 println("photo="+back.vehicles.single().photoUri+" insurer="+back.entries.single().policyInsurer+" missingReminderAccepted="+back.reminders.isEmpty())
 println("truncated="+BackupCodec.decode(bytes.copyOf(bytes.size-1)))
 println("legacy="+(BackupCodec.decode(File("server/test/fixtures/m4-signed-export.json").readBytes()) is BackupResult.Success))
}
```

**run.sh**

```bash
set -eu
d=$1
s=app/src/main/java/org/unishiasy/vehiclelog
( echo 'package org.unishiasy.vehiclelog.data'; sed -n '/^private val unpricedServiceCategories/,/^internal fun isKnownEntryCategory/p' "$s/data/LedgerRepository.kt" ) > "$d/Categories.kt"
lib="$HOME/.gradle/caches/modules-2/files-2.1"
cp=$(find "$lib/androidx.room/room-common-jvm" "$lib/org.jetbrains.kotlinx/kotlinx-serialization-core-jvm" "$lib/org.jetbrains.kotlinx/kotlinx-serialization-json-jvm" -name '*.jar' ! -name '*sources*' | paste -sd:)
k=/opt/android-studio/plugins/Kotlin/kotlinc/bin
bash "$k/kotlinc" -cp "$cp" "$s"/domain/*.kt "$s"/data/local/{HistoryEntry,*Entity}.kt "$s"/data/{EntryInput,ReminderRules,MonthlyReporting}.kt "$s"/data/backup/{BackupCodec,BackupValidation,BackupSnapshot,StrictBackupJson}.kt "$s"/ui/ledger/HistoryFilterState.kt "$d"/*.kt -d "$d/probe.jar"
bash "$k/kotlin" -cp "$cp:$d/probe.jar" probe.ProbeKt "$d/current.json"
```

**sql.py**

```python
import sqlite3 as q,re,json,ast,pathlib as p
root=p.Path('app/src/main/java/org/unishiasy/vehiclelog/data/local')
steps=re.split(r'(?:internal )?val MIGRATION_\d_\d =', (root/'Migrations.kt').read_text())[1:]
trigger=(root/'ReminderConstraints.kt').read_text().split('"""')[1]
def guards(db):
 for op in ('INSERT','UPDATE'): db.execute(trigger.replace('${operation.lowercase()}',op.lower()).replace('$operation',op))
def migrate(db,i):
 for triple,plain in re.findall(r'db\.execSQL\(\s*(?:"""(.*?)"""\.trimIndent\(\)|((?:"[^"]*"\s*\+?\s*)+))',steps[i-1],re.S):
  db.execute(triple or ''.join(ast.literal_eval(s) for s in re.findall(r'"[^"]+"',plain)))
 if i==3: guards(db)
for v in range(1,8):
 for guarded in ([False,True] if v>=4 else [False]):
  db=q.connect(':memory:');db.execute('pragma foreign_keys=on')
  for t in json.loads(next(p.Path('app/schemas').glob('*/%d.json'%v)).read_text())['database']['entities']:
   for obj in [t,*t.get('indices',[])]: db.execute(obj['createSql'].replace('${TABLE_NAME}',t['tableName']))
  if guarded: guards(db)
  db.execute("insert into vehicles(id,kind,displayLabel) values('v','car','synthetic')")
  if v>=2: db.execute("insert into entries(id,vehicleId,category,occurredOn,createdAtEpochMillis,amountRials) values('e','v','wash','2025-03-21',0,9223372036854775807)")
  if v>=3: db.execute("insert into odometer_readings values('o','v','2025-03-21',100,'e')")
  if v>=4: db.execute("insert into reminders values('r','v','existing',null,100,'active')")
  tables=['vehicles','entries','odometer_readings','reminders'][:min(v,4)]
  rows={t:db.execute('select * from '+t).fetchone() for t in tables}
  for i in range(v,7): migrate(db,i)
  for t,r in rows.items(): assert db.execute('select * from '+t).fetchone()[:len(r)]==r
  assert db.execute('pragma integrity_check').fetchone()==('ok',) and not db.execute('pragma foreign_key_check').fetchall()
  try: db.execute("insert into reminders values('bad','v','bad',null,null,'active')"); rejected=False
  except q.IntegrityError: rejected=True
  assert rejected==(guarded or v<4)
  print(v,guarded,db.execute("select count(*) from sqlite_master where type='trigger'").fetchone()[0],rejected)
print('SQLite',q.sqlite_version)
```

**recovery.py**

```python
import os,sqlite3 as sql,tempfile
from pathlib import Path
with tempfile.TemporaryDirectory() as isolated:
 p=Path(isolated)/'synthetic.sqlite'
 a=sql.connect(p,isolation_level=None)
 a.execute('pragma journal_mode=WAL')
 a.execute('create table vehicles(id text primary key)')
 a.execute('create table entries(id text primary key,vehicleId text references vehicles)')
 a.close()
 pid=os.fork()
 if pid==0:
  b=sql.connect(p); b.execute('begin immediate'); b.execute("insert into vehicles values('half')"); os._exit(17)
 assert os.waitpid(pid,0)[1]==17<<8
 a=sql.connect(p,isolation_level=None); b=sql.connect(p,isolation_level=None,timeout=0)
 assert not a.execute('select * from vehicles').fetchall()
 a.execute('begin immediate')
 a.execute("insert into vehicles values('winner')")
 try: b.execute('begin immediate'); raise AssertionError
 except sql.OperationalError as e: assert 'locked' in str(e)
 a.commit()
 b.execute('begin immediate'); assert b.execute('select count(*) from vehicles').fetchone()==(1,); b.rollback()
 a.execute('begin'); snapshot=a.execute('select count(*) from entries').fetchone()
 b.execute("insert into entries values('late','winner')")
 assert a.execute('select count(*) from entries').fetchone()==snapshot==(0,)
 a.commit(); assert a.execute('select count(*) from entries').fetchone()==(1,)
 print("interrupted transaction rolled back; second writer blocked; retry saw winner; export read snapshot stable")
```

Run with `d` set to the temporary directory containing the four files. The Node command tests an actual one-car Android export and a one-field control. The server command uses the repository's isolated fixture launcher.

```bash
bash "$d/run.sh" "$d"
python3 "$d/sql.py"
python3 "$d/recovery.py"
export PATH="$HOME/.nvm/versions/node/v26.13.1/bin:$PATH"
node --input-type=module - "$d/current.json" <<'JS'
import fs from 'node:fs';
import {snapshotProblem} from './server/src/snapshot-codec.ts';
const current = fs.readFileSync(process.argv[2]);
const legacy = fs.readFileSync('server/test/fixtures/m4-signed-export.json');
const control = JSON.parse(current);
delete control.vehicles[0].tankCapacityMl;
for (const bytes of [legacy, current, Buffer.from(JSON.stringify(control))]) {
    console.log(snapshotProblem(bytes) ?? 'accepted');
}
JS
VEHICLE_PG_TOOLS="$PWD/build/m51-sid.NWSfg7/root" bash server/test/local-postgres.sh test
```

Expected validator output on the audited tree is `accepted / snapshot_invalid / accepted`. The probe prints observed values, including the defects, so they can be compared after remediation. The server suite requires permission to bind a private Unix socket and exercise its loopback listener.
