package hudson.plugins.logparser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateFilterTest {
    private final DuplicateFilter filter = new DuplicateFilter();

    @Test
    void firstOccurrenceIsNotDuplicate() {
        assertThat(filter.isDuplicate(LogParserConsts.ERROR, "error CS1002")).isFalse();
    }

    @Test
    void repeatedLineWithSameStatusIsDuplicate() {
        filter.isDuplicate(LogParserConsts.ERROR, "error CS1002");
        assertThat(filter.isDuplicate(LogParserConsts.ERROR, "error CS1002")).isTrue();
    }

    @Test
    void sameTextWithDifferentStatusIsNotDuplicate() {
        filter.isDuplicate(LogParserConsts.ERROR, "problem");
        assertThat(filter.isDuplicate(LogParserConsts.WARNING, "problem")).isFalse();
    }

    @Test
    void timestampPrefixIsIgnored() {
        filter.isDuplicate(LogParserConsts.ERROR, "2026-12-10 10:00:01.123  error CS1002");
        assertThat(filter.isDuplicate(LogParserConsts.ERROR, "2026-12-10 10:05:09.999  error CS1002")).isTrue();
    }

    @Test
    void unmatchedAndStartLinesAreNeverDuplicates() {
        assertThat(filter.isDuplicate(null, "text")).isFalse();
        assertThat(filter.isDuplicate(null, "text")).isFalse();
        assertThat(filter.isDuplicate(LogParserConsts.START, "section")).isFalse();
        assertThat(filter.isDuplicate(LogParserConsts.START, "section")).isFalse();
    }
}
