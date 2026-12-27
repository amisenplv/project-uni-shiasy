package org.unishiasy.vehiclelog.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `entries` (
                `id` TEXT NOT NULL,
                `vehicleId` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `occurredOn` TEXT NOT NULL,
                `createdAtEpochMillis` INTEGER NOT NULL,
                `notes` TEXT,
                `amountRials` INTEGER,
                `fuelVolumeMl` INTEGER,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_entries_vehicleId_occurredOn` ON `entries` (`vehicleId`, `occurredOn`)",
        )
    }
}

internal val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `odometer_readings` (
                `id` TEXT NOT NULL,
                `vehicleId` TEXT NOT NULL,
                `occurredOn` TEXT NOT NULL,
                `kilometers` INTEGER NOT NULL,
                `entryId` TEXT,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(`entryId`) REFERENCES `entries`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_odometer_readings_vehicleId_occurredOn` " +
                "ON `odometer_readings` (`vehicleId`, `occurredOn`)",
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_odometer_readings_entryId` ON `odometer_readings` (`entryId`)",
        )
    }
}

internal val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `reminders` (
                `id` TEXT NOT NULL,
                `vehicleId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `dueOn` TEXT,
                `dueKilometers` INTEGER,
                `state` TEXT NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`vehicleId`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminders_vehicleId` ON `reminders` (`vehicleId`)")
        installReminderConstraints(db)
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `station_name` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `is_full_tank` INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `occurredAtMinute` INTEGER")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyType` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyExpiresOn` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyReminder` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `vehicles` ADD COLUMN `tankCapacityMl` INTEGER")
        db.execSQL("ALTER TABLE `vehicles` ADD COLUMN `photoUri` TEXT")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyInsurer` TEXT")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `fuelUnitPriceRialsPerLiter` INTEGER")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyNumber` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyDiscountPercent` INTEGER")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `policyCoverageRials` INTEGER")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `receipt_photo_uri` TEXT")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `tags` TEXT")
    }
}

val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `entry_templates` (
                `id` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `amount_rials` INTEGER,
                `notes` TEXT,
                `tags` TEXT,
                `created_at_epoch_millis` INTEGER NOT NULL,
                PRIMARY KEY(`id`)
            )
            """.trimIndent(),
        )
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `repeat_interval_months` INTEGER")
        db.execSQL("ALTER TABLE `reminders` ADD COLUMN `repeat_interval_km` INTEGER")
        val hadReminderTrigger = db.query(
            "SELECT 1 FROM sqlite_master WHERE type = 'trigger' AND name = 'reminder_validate_insert'",
        ).use { it.moveToFirst() }
        if (hadReminderTrigger) {
            installReminderConstraints(db)
        }
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `income_source` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `work_minutes` INTEGER")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `trip_count` INTEGER")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `commission_rials` INTEGER")
    }
}

val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `vehicles` ADD COLUMN `is_bi_fuel` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `fuel_type` TEXT")
        db.execSQL("ALTER TABLE `entries` ADD COLUMN `missed_previous_fill_up` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `trips` (
                `id` TEXT NOT NULL,
                `vehicle_id` TEXT NOT NULL,
                `occurred_on` TEXT NOT NULL,
                `origin` TEXT NOT NULL,
                `destination` TEXT NOT NULL,
                `distance_km` INTEGER NOT NULL,
                `purpose` TEXT NOT NULL,
                `estimated_fuel_cost_rials` INTEGER,
                `notes` TEXT,
                `created_at_epoch_millis` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`vehicle_id`) REFERENCES `vehicles`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_trips_vehicle_id_occurred_on` ON `trips` (`vehicle_id`, `occurred_on`)")
    }
}
