import java.nio.charset.StandardCharsets;
import java.util.*;
import org.unishiasy.vehiclelog.data.backup.*;
import org.unishiasy.vehiclelog.data.local.HistoryEntry;
import org.unishiasy.vehiclelog.domain.*;
import org.unishiasy.vehiclelog.ui.ledger.*;

class Baseline {
    static final String VEHICLE = "00000000-0000-4000-8000-000000000001";
    static final UUID ENTRY = UUID.fromString("00000000-0000-4000-8000-000000000002");
    static void require(boolean valid) { if (!valid) throw new AssertionError(); }

    static HistoryEntry fill(int day, String vehicle, Long km, Long ml, boolean full) {
        return new HistoryEntry("fill-" + day + vehicle, vehicle, "fuel",
            "2026-12-%02d".formatted(day), 42L, null, 1_500_000L, ml, km, null, full,
            null, null, null, false, null);
    }

    static void check(String name, Double expected, List<HistoryEntry> entries) {
        var numeric = FuelConsumptionCalculator.INSTANCE.calculateAverageL100Km(entries, VEHICLE);
        var intervals = FuelConsumptionCalculator.INSTANCE.calculateIntervals(entries, VEHICLE);
        require(Objects.equals(expected, numeric));
        require(expected == null ? intervals.isEmpty() :
            intervals.size() == 1 && expected == intervals.getFirst().getConsumptionL100Km());
        System.out.println(name + " both APIs: " + (numeric == null ? "unavailable" : numeric + " L/100 km"));
    }

    static BackupResult<?> backup(String version, String volume, String extraFields) {
        String json = """
            {"formatVersion":%s,"exportedAt":"2026-12-06T12:00:00Z","currencyUnit":"legacy_irr",
            "vehicles":[{"id":"%s","kind":"car","displayLabel":"Synthetic",
            "catalogKey":null,"productionYear":null,"productionYearCalendar":null}],
            "entries":[{"id":"%s","vehicleId":"%s","category":"fuel",
            "occurredOn":"2026-12-06","createdAtEpochMillis":42,"notes":null,"amountRials":3000001,
            "fuelVolumeMl":%s%s}],"readings":[],"reminders":[]}
            """.formatted(version, VEHICLE, ENTRY, VEHICLE, volume, extraFields);
        return BackupCodec.INSTANCE.decode(json.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) {
        require(Money.INSTANCE.parseToman("۱۵۰٬۰۰۰").equals(new TomanParseResult.Amount(1_500_000L)));
        require(Money.INSTANCE.parseToman("٣٠٠٬٠٠٠٫١").equals(new TomanParseResult.Amount(3_000_001L)));
        for (String invalid : List.of("0", "-1", "1.01", "922337203685477580.8")) {
            require(Money.INSTANCE.parseToman(invalid) == TomanParseResult.Invalid.INSTANCE);
        }
        System.out.println("Money: 150000 toman = 1500000 rials; 300000.1 = 3000001; zero/negative/precision/overflow rejected");

        var draft = new EntryDraft(VEHICLE, ENTRY, 42L, false, EntryCategory.Fuel,
            "۱۵۰٬۰۰۰", "", "2026-12-06", "", "", null, false, "", "", false, "", null,
            "", false, "", null, null, null, "");
        var rejected = (DraftValidation.Invalid) draft.validate();
        require(rejected.getErrors().keySet().equals(Set.of(EntryField.Volume, EntryField.UnitPrice)));
        System.out.println("Entry draft: exact amount typed, rejected with Volume and UnitPrice errors");

        var detailed = (BackupResult.Success<?>) backup("1", "10000", "");
        var snapshot = (BackupSnapshot) detailed.getValue();
        require(snapshot.getEntries().getFirst().getAmountRials() == 3_000_001L);
        require(snapshot.getEntries().getFirst().getFuelVolumeMl() == 10_000L);
        require(BackupCodec.INSTANCE.encode(snapshot) instanceof BackupResult.Success<?>);
        require(backup("1", "null", "").equals(new BackupResult.Failure(BackupError.InvalidEntry)));
        require(backup("1", "0", "").equals(new BackupResult.Failure(BackupError.InvalidEntry)));
        require(backup("1", "10000", ",\"fuelUnitPriceRialsPerLiter\":15000") instanceof BackupResult.Failure);
        require(backup("2", "null", "").equals(new BackupResult.Failure(BackupError.UnsupportedVersion)));
        System.out.println("Backup v1: supported older detailed row read and encoded, exact 3000001 rials and 10000 ml");
        System.out.println("Backup v1: null and zero volume rejected as InvalidEntry, extra tariff key rejected");
        System.out.println("Backup v2: current reader rejects as UnsupportedVersion before restore");

        // The policy and reminder loops currently validate each row separately.
        String policyWithoutReminder = new String((byte[]) ((BackupResult.Success<?>)
            BackupCodec.INSTANCE.encode(snapshot)).getValue(), StandardCharsets.UTF_8)
            .replace("\"category\":\"fuel\"", "\"category\":\"insurance\"")
            .replace("\"fuelVolumeMl\":10000", "\"fuelVolumeMl\":null")
            .replace("\"policyType\":null", "\"policyType\":\"third_party\"")
            .replace("\"policyExpiresOn\":null", "\"policyExpiresOn\":\"2027-12-06\"")
            .replace("\"policyReminder\":false", "\"policyReminder\":true");
        var policyResult = (BackupResult.Success<?>) BackupCodec.INSTANCE.decode(
            policyWithoutReminder.getBytes(StandardCharsets.UTF_8));
        var policySnapshot = (BackupSnapshot) policyResult.getValue();
        require(policySnapshot.getEntries().getFirst().getPolicyReminder());
        require(policySnapshot.getReminders().isEmpty());
        System.out.println("M1-03 baseline: v1 decodes an enabled insurance expiry with no associated reminder");

        var opening = fill(1, VEHICLE, 1_000L, 40_000L, true);
        var partial = fill(2, VEHICLE, null, 10_000L, false);
        var unknown = fill(2, VEHICLE, null, null, false);
        var closing = fill(3, VEHICLE, 1_200L, 10_000L, true);
        var unknownOpening = fill(1, VEHICLE, 1_000L, null, true);
        var unknownClosing = fill(3, VEHICLE, 1_200L, null, true);
        var laterClosing = fill(5, VEHICLE, 1_400L, 8_000L, true);
        check("A", 10.0, List.of(opening, partial, closing));
        check("B", null, List.of(opening, unknown, closing));
        check("C", null, List.of(opening, unknownClosing));
        check("D", 10.0, List.of(unknownOpening, partial, closing));
        check("E before", null, List.of(opening, unknown, closing));
        check("E after synthetic row replacement", 10.0, List.of(opening, partial, closing));
        check("F", 4.0, List.of(opening, unknown, closing, laterClosing));
        check("G", 10.0, List.of(opening, partial, closing, fill(2, "other", null, null, false)));
    }
}
