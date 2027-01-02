package com.ttncrm.activities.application;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class ICalendarGenerator {

    private static final DateTimeFormatter ICS_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private ICalendarGenerator() {}

    public static String generate(
            UUID activityId,
            String summary,
            String description,
            Instant startAt,
            Instant endAt
    ) {
        Instant effectiveStart = startAt != null ? startAt : Instant.now();
        Instant effectiveEnd = endAt != null ? endAt : effectiveStart.plus(60, ChronoUnit.MINUTES);
        String nowStamp = ICS_FORMAT.format(Instant.now());

        StringBuilder sb = new StringBuilder();
        sb.append("BEGIN:VCALENDAR\r\n");
        sb.append("VERSION:2.0\r\n");
        sb.append("PRODID:-//TTNCRM//Calendar Sync//EN\r\n");
        sb.append("CALSCALE:GREGORIAN\r\n");
        sb.append("METHOD:REQUEST\r\n");
        sb.append("BEGIN:VEVENT\r\n");
        sb.append("UID:").append(activityId).append("@ttncrm.local\r\n");
        sb.append("DTSTAMP:").append(nowStamp).append("\r\n");
        sb.append("DTSTART:").append(ICS_FORMAT.format(effectiveStart)).append("\r\n");
        sb.append("DTEND:").append(ICS_FORMAT.format(effectiveEnd)).append("\r\n");
        sb.append("SUMMARY:").append(escapeText(summary)).append("\r\n");
        if (description != null && !description.isBlank()) {
            sb.append("DESCRIPTION:").append(escapeText(description)).append("\r\n");
        }
        sb.append("STATUS:CONFIRMED\r\n");
        sb.append("END:VEVENT\r\n");
        sb.append("END:VCALENDAR\r\n");
        return sb.toString();
    }

    private static String escapeText(String raw) {
        if (raw == null) {
            return "";
        }
        return raw
                .replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }
}
