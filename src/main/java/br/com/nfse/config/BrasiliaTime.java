package br.com.nfse.config;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

/**
 * Horário de Brasília — the civil time of every timestamp on a Brazilian fiscal
 * document. An NFS-e is a Brazilian document, so {@code dhEmi}, {@code dCompet}
 * and {@code dhEvento} are always Brazilian local time, whatever zone the host
 * happens to run in.
 *
 * <p>This matters concretely: a Linux container defaults to UTC, and at 02:30 UTC
 * on the first of a month it is still 23:30 of the previous day in Brasília — a
 * host-zone timestamp would book the note into the <em>next month's</em>
 * competência and record an emission time three hours off.
 *
 * <p>Brazil abolished daylight saving in 2019, so the offset is -03:00 all year;
 * the zone (not a fixed offset) is used anyway so historic dates and any future
 * change stay correct.
 */
public final class BrasiliaTime {

    /** America/Sao_Paulo — the reference zone for horário de Brasília. */
    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** The layout's TSDateTimeUTC accepts only numeric whole-hour offsets, never 'Z'. */
    public static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssxxx");

    private BrasiliaTime() {
    }

    /** A system clock pinned to Brasília — the {@code Clock} bean the services get. */
    public static Clock clock() {
        return Clock.system(ZONE);
    }

    /**
     * How far behind "now" a generated document timestamp is set. SEFIN rejects a
     * DPS whose {@code dhEmi} is later than its own processing time (E0008), and
     * SEFIN's clock runs behind true time: on 2026-11-30 production rejected three
     * notes in a row, each stamped from an NTP-synced host, while SEFIN's
     * {@code Date} header measured ~1-1.5s behind NTP. A host that is merely
     * correct must therefore stamp in the past; a minute absorbs SEFIN's lag plus
     * ordinary host drift (a laptop's Docker VM after sleep) with room to spare.
     */
    public static final Duration SEFIN_CLOCK_MARGIN = Duration.ofSeconds(60);

    /**
     * The moment a document generated now is stamped with: Brasília time, whole
     * seconds, {@link #SEFIN_CLOCK_MARGIN} in the past. Callers that need both a
     * timestamp and a date (dhEmi and a defaulted dCompet) take both from one
     * call, so a note sent just after midnight cannot carry a competência dated
     * after its own emission.
     */
    public static OffsetDateTime issueMoment(Clock clock) {
        return OffsetDateTime.now(clock.withZone(ZONE)).minus(SEFIN_CLOCK_MARGIN).withNano(0);
    }

    /** {@link #issueMoment(Clock)} formatted for the layout — dhEmi, dhEvento. */
    public static String issueTimestamp(Clock clock) {
        return format(issueMoment(clock));
    }

    /** A moment formatted as the layout's TSDateTimeUTC, in Brasília time. */
    public static String format(OffsetDateTime moment) {
        return moment.atZoneSameInstant(ZONE).format(TIMESTAMP);
    }

    /**
     * Now, in Brasília, for audit timestamps that are not part of a signed
     * document — a stored record's created/updated time. Document timestamps go
     * through {@link #now(Clock)} with the injected clock, so tests can pin them.
     *
     * <p>Millisecond precision, unlike the layout's whole seconds: two notes
     * issued in the same second must still sort in the order they happened.
     * The format stays fixed-width ISO, so lexicographic order is chronological.
     */
    public static String now() {
        return OffsetDateTime.now(clock().withZone(ZONE))
                .truncatedTo(ChronoUnit.MILLIS)
                .format(AUDIT_TIMESTAMP);
    }

    private static final DateTimeFormatter AUDIT_TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSxxx");

    /**
     * Re-expresses an offset-carrying ISO timestamp in Brasília time. Values that
     * already carry -03:00 (everything SEFIN sends) come back unchanged; anything
     * else is converted rather than read at face value. Unparseable input is
     * returned as-is — rendering a document is never worth an exception.
     */
    public static String toBrasilia(String isoTimestamp) {
        try {
            return OffsetDateTime.parse(isoTimestamp).atZoneSameInstant(ZONE).format(TIMESTAMP);
        } catch (RuntimeException e) {
            return isoTimestamp;
        }
    }
}
