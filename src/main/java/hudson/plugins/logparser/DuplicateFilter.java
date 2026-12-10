package hudson.plugins.logparser;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Detects repeated log lines that matched a status (error, warning, ...).
 * A Timestamper prefix is ignored, so identical lines logged at different times are duplicates.
 */
class DuplicateFilter {
    private static final Pattern TIMESTAMP_PREFIX =
            Pattern.compile("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3}  ");

    private final Set<String> seen = new HashSet<>();

    /**
     * @param status the status of the line, may be null (no match)
     * @param line   the log line
     * @return true if a line with the same status and text was seen before
     */
    boolean isDuplicate(final String status, final String line) {
        if (status == null || LogParserConsts.START.equals(status)) {
            return false;
        }
        final String text = TIMESTAMP_PREFIX.matcher(line).replaceFirst("");
        return !seen.add(status + '\0' + text);
    }
}
