package io.quarkiverse.modulith.moments.support;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.time.zone.ZoneRulesException;
import java.time.zone.ZoneRulesProvider;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * Time zones with the unusual daylight saving transitions of 2026, written down here instead of read from the time
 * zone database of the JDK, whose rules for the real zones change with its updates.
 */
final class FixedTransitionZones extends ZoneRulesProvider {

    private static final ZoneOffset PLUS_10_30 = ZoneOffset.ofHoursMinutes(10, 30);
    private static final ZoneOffset PLUS_12_45 = ZoneOffset.ofHoursMinutes(12, 45);
    private static final ZoneOffset PLUS_13_45 = ZoneOffset.ofHoursMinutes(13, 45);

    /**
     * {@code Fixture/MidnightGap} skips the hour after midnight, like Asia/Beirut. {@code Fixture/HalfHourShift} moves
     * its clock by half an hour, like Australia/Lord_Howe. {@code Fixture/QuarterHourOffset} has an offset with a
     * quarter of an hour and changes it at 03:45, like Pacific/Chatham.
     */
    private static final Map<String, ZoneRules> ZONES = Map.of(
            "Fixture/MidnightGap", rules(ZoneOffset.ofHours(2), ZoneOffset.ofHours(2),
                    transition("2026-03-29T00:00", ZoneOffset.ofHours(2), ZoneOffset.ofHours(3))),
            "Fixture/HalfHourShift", rules(PLUS_10_30, ZoneOffset.ofHours(11),
                    transition("2026-04-05T02:00", ZoneOffset.ofHours(11), PLUS_10_30),
                    transition("2026-10-04T02:00", PLUS_10_30, ZoneOffset.ofHours(11))),
            "Fixture/QuarterHourOffset", rules(PLUS_12_45, PLUS_13_45,
                    transition("2026-04-05T03:45", PLUS_13_45, PLUS_12_45)));

    private static ZoneOffsetTransition transition(String local, ZoneOffset before, ZoneOffset after) {
        return ZoneOffsetTransition.of(LocalDateTime.parse(local), before, after);
    }

    private static ZoneRules rules(ZoneOffset standard, ZoneOffset first, ZoneOffsetTransition... transitions) {
        return ZoneRules.of(standard, first, List.of(), List.of(transitions), List.of());
    }

    @Override
    protected Set<String> provideZoneIds() {
        return ZONES.keySet();
    }

    @Override
    protected ZoneRules provideRules(String zoneId, boolean forCaching) {
        return Optional.ofNullable(ZONES.get(zoneId))
                .orElseThrow(() -> new ZoneRulesException("Unknown time zone " + zoneId));
    }

    @Override
    protected NavigableMap<String, ZoneRules> provideVersions(String zoneId) {
        return new TreeMap<>(Map.of("fixed", provideRules(zoneId, false)));
    }
}
