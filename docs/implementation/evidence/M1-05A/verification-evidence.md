# Verification Evidence (M1-05A)

## 1. Source & Environment Identity

- **Repository HEAD:** `e66b817a460354c6a7d469bc5928a203487bc0c3` (with existing working-tree changes from M1-01, M1-03, M2-01; no production code or schemas modified by M1-05A).
- **Host JVM:** OpenJDK Corretto `17.0.21.1` (for isolated `CapacityProbe.java` execution); Gradle `9.6.0` (offline).

## 2. Existing Backup Test Baseline

**Command:**
```bash
./gradlew --offline --no-daemon --console=plain --max-workers=2 \
  -Pandroid.builder.sdkDownload=false -Porg.gradle.java.installations.auto-download=false \
  -Pkotlin.compiler.execution.strategy=in-process \
  :app:testDebugUnitTest --tests '*BackupCodecTest' --tests '*BackupInputTest'
```
- **Result:** `BUILD SUCCESSFUL in 18s` (all `BackupCodecTest` and `BackupInputTest` cases passed).

## 3. Isolated Capacity & Failure-Injection Probe

- **Fixture generator:** Isolated `CapacityProbe.java` (stored in conversation scratch dir `/home/amir/.gemini/antigravity/brain/83cea97c-69dc-4ba7-bbc8-736123205c57/scratch/CapacityProbe.java`, outside the repository).
- **Target classes:** Compiled debug classes under `app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes` (`BackupCodec`, `BackupValidation`, `BackupInputKt`, `EntryEntity`, `VehicleEntity`, `OdometerReadingEntity`, `ReminderEntity`, `EntryInputKt`).
- **Command:**
```bash
gradle_cache="${GRADLE_USER_HOME:-$HOME/.gradle}"
json=$(find "$gradle_cache/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-serialization-json-jvm" -name "*.jar" ! -name "*sources*" | head -n 1)
core=$(find "$gradle_cache/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-serialization-core-jvm" -name "*.jar" ! -name "*sources*" | head -n 1)
stdlib=$(find "$gradle_cache/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib" -name "kotlin-stdlib-*.jar" ! -name "*sources*" ! -name "*jdk*" | sort -V | tail -n 1)
classes="app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes"
rjar="app/build/intermediates/compile_and_runtime_r_class_jar/debug/processDebugResources/R.jar"
java -Xmx1g -cp "$classes:$rjar:$json:$core:$stdlib" ".../scratch/CapacityProbe.java"
```

### Observed Output
```text
=== 1. Structural Overhead ===
ENCODE_OK | empty_snapshot | bytes=139 (0.000 MiB)
ENCODE_OK | 1_vehicle_only | bytes=339 (0.000 MiB)
ENCODE_OK | 1_vehicle_1_fuel | bytes=734 (0.001 MiB)
ENCODE_OK | 1_vehicle_1_expense | bytes=735 (0.001 MiB)
ENCODE_OK | 1_vehicle_1_insurance_and_reminder | bytes=964 (0.001 MiB)
ENCODE_OK | 1_vehicle_1_reading | bytes=495 (0.000 MiB)
ENCODE_OK | 1_vehicle_1_reminder | bytes=531 (0.001 MiB)

=== 2. Row-Count Boundaries ===
ENCODE_OK | 100_vehicles | bytes=20230 (0.019 MiB)
DECODE_OK | 100_vehicles | vehicles=100 entries=0 readings=0 reminders=0
ENCODE_FAIL | 101_vehicles | error=CollectionLimit (expected=CollectionLimit)
ENCODE_OK | 5000_reminders | bytes=974231 (0.929 MiB)
DECODE_OK | 5000_reminders | vehicles=1 entries=0 readings=0 reminders=5000
ENCODE_FAIL | 5001_reminders | error=CollectionLimit (expected=CollectionLimit)
ENCODE_OK | 20000_readings | bytes=3140338 (2.995 MiB)
DECODE_OK | 20000_readings | vehicles=1 entries=0 readings=20000 reminders=0
ENCODE_FAIL | 20001_readings | error=CollectionLimit (expected=CollectionLimit)

=== 3. Entries vs 4 MiB Byte Limit ===
MINIMAL_ENTRIES | n=1000 | bytes=346231 (0.330 MiB)
MINIMAL_ENTRIES | n=5000 | bytes=1734231 (1.654 MiB)
MINIMAL_ENTRIES | n=10000 | bytes=3469232 (3.309 MiB)
MINIMAL_ENTRIES | n=11000 | bytes=3817232 (3.640 MiB)
MINIMAL_ENTRIES | n=12000 | bytes=4165232 (3.972 MiB)
MINIMAL_ENTRIES | n=15000 | FAILED=SizeLimit
MINIMAL_ENTRIES | n=20000 | FAILED=SizeLimit

=== 4. UTF-8 Multibyte Persian Text & String Length ===
persianNote500 chars=505 utf8Bytes=915
MAX_SINGLE_PERSIAN_CHARS_IN_4MIB=2096800 (utf8_bytes_of_string=4193600)

=== 5. Production-like Mixed Histories ===
ENCODE_OK | 5yr_1veh_mixed (325 entries, 260 readings, 10 reminders) | bytes=187428 (0.179 MiB)
DECODE_OK | 5yr_1veh_mixed | vehicles=1 entries=325 readings=260 reminders=10
10yr_2veh_heavy (4520 entries, 4000 readings, 40 reminders) | bytes=2657212 (2.534 MiB)
MIXED_FUEL_PLUS_READING | pairs=4000 | bytes=2323438 (2.216 MiB) | encodeMs=116.1 | decodeMs=186.7 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=4500 | bytes=2613938 (2.493 MiB) | encodeMs=70.8 | decodeMs=104.8 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=5000 | bytes=2904438 (2.770 MiB) | encodeMs=80.1 | decodeMs=155.5 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=5500 | bytes=3194938 (3.047 MiB) | encodeMs=73.5 | decodeMs=118.5 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=6000 | bytes=3485438 (3.324 MiB) | encodeMs=75.9 | decodeMs=120.4 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=6500 | bytes=3775938 (3.601 MiB) | encodeMs=93.6 | decodeMs=128.0 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=7000 | bytes=4066438 (3.878 MiB) | encodeMs=94.6 | decodeMs=142.3 | decodeOk=true
MIXED_FUEL_PLUS_READING | pairs=7500 | FAILED=SizeLimit

=== 6. BackupInput.readBackupBytes Failure & Boundary Injection ===
readBackupBytes(4MiB) length=4194304
readBackupBytes(4MiB+1) length=null
readBackupBytes(IOException) threw as expected: injected read failure
DECODE_FAIL | truncated_by_1_byte | error=MalformedJson (expected=MalformedJson)
```

### 3b. 16 MiB V2 Target Probe (`Probe16MiB.java`)

- **Fixture generator:** Isolated `Probe16MiB.java` (stored in `/home/amir/.gemini/antigravity/brain/b80e1355-b840-4441-b98e-7ec217cfc4d6/scratch/Probe16MiB.java`, outside the repository).
- **Command:** `java -Xmx1g -cp "$json:$core:$stdlib" ".../scratch/Probe16MiB.java"`
- **Observed Output:**
```text
V2_FUEL_PAIRS=25000 | bytes=15272662 (14.57 MiB) | <=16MiB=true | jsonValues=550016 | encodeMs=436.7 | jsonParseMs=232.9
V2_FUEL_PAIRS=28000 | bytes=17108662 (16.32 MiB) | <=16MiB=false | jsonValues=616016 | encodeMs=172.2 | jsonParseMs=199.7
V2_FUEL_PAIRS=28500 | bytes=17414662 (16.61 MiB) | <=16MiB=false | jsonValues=627016 | encodeMs=198.0 | jsonParseMs=143.0
V2_FUEL_PAIRS=29000 | bytes=17720662 (16.90 MiB) | <=16MiB=false | jsonValues=638016 | encodeMs=160.9 | jsonParseMs=166.0
V2_MINIMAL_WASH=40000 | bytes=15680319 (14.95 MiB) | <=16MiB=true | jsonValues=640016
V2_MINIMAL_WASH=45000 | bytes=17640319 (16.82 MiB) | <=16MiB=false | jsonValues=720016
V2_MINIMAL_WASH=46000 | bytes=18032319 (17.20 MiB) | <=16MiB=false | jsonValues=736016
```

## 4. Environmental Limitations

- Host JVM timings do not represent low-RAM Android handset ART memory pressure (`RC-07` / `RC-09` remain pending at `M0-03`).
- Real Android `DocumentsUI` / SAF provider behavior across vendor file managers is not exercisable on host JVM (`RC-07`).
