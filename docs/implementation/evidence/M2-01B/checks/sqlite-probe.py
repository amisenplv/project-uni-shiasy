import json
import sqlite3
import tempfile
from pathlib import Path

schema_dir = Path("app/schemas/org.unishiasy.vehiclelog.data.local.VehicleDatabase")
for version in range(2, 8):
    schema = json.loads((schema_dir / f"{version}.json").read_text())["database"]
    entry = next(row for row in schema["entities"] if row["tableName"] == "entries")
    assert not next(f for f in entry["fields"] if f["columnName"] == "fuelVolumeMl").get("notNull", False)
    assert not any("rate" in f["columnName"].lower() or "price" in f["columnName"].lower() for f in entry["fields"])
print("Room entry exports v2–7: nullable fuelVolumeMl; no persisted rate column")

with tempfile.TemporaryDirectory() as tmp:
    path = Path(tmp) / "synthetic.db"
    with sqlite3.connect(path) as db:
        db.execute("PRAGMA foreign_keys = ON")
        for entity in schema["entities"]:
            db.execute(entity["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
            for index in entity.get("indices", []):
                db.execute(index["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
        db.execute("INSERT INTO vehicles (id, kind, displayLabel) VALUES ('car', 'car', 'synthetic')")
        db.execute("""
          INSERT INTO entries (id,vehicleId,category,occurredOn,createdAtEpochMillis,amountRials,fuelVolumeMl)
          VALUES ('unknown','car','fuel','2026-12-06',42,1500000,NULL),
                 ('detailed','car','fuel','2026-12-06',43,3000001,10000)
        """)
    db.close()
    with sqlite3.connect(path) as db:
        assert db.execute("SELECT id,amountRials,fuelVolumeMl FROM entries ORDER BY id").fetchall() == [
            ("detailed", 3000001, 10000), ("unknown", 1500000, None),
        ]
        assert db.execute("SELECT SUM(amountRials) FROM entries WHERE category='fuel'").fetchone()[0] == 4500001
        assert db.execute("PRAGMA foreign_key_check").fetchall() == []
        assert db.execute("PRAGMA integrity_check").fetchone() == ("ok",)
    db.close()
print("v7 exported DDL / raw SQLite reopen: 1500000 rials + null and 3000001 rials + 10000 ml; fuel sum 4500001; FK and integrity clean")
