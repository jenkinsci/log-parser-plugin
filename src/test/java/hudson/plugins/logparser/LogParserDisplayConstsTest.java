package hudson.plugins.logparser;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogParserDisplayConstsTest {

    @Test
    void defaultsAreKept() {
        LogParserDisplayConsts c = new LogParserDisplayConsts();
        assertThat(c.getColorTable())
                .containsEntry(LogParserConsts.ERROR, "red")
                .containsEntry(LogParserConsts.WARNING, "orange")
                .containsEntry(LogParserConsts.INFO, "blue");
    }

    @Test
    void customColorsAreUsed() {
        LogParserDisplayConsts c = new LogParserDisplayConsts("#C00", " black ", "#123456");
        assertThat(c.getColorTable())
                .containsEntry(LogParserConsts.ERROR, "#C00")
                .containsEntry(LogParserConsts.WARNING, "black")
                .containsEntry(LogParserConsts.INFO, "#123456");
    }

    @Test
    void invalidColorsFallBackToDefault() {
        LogParserDisplayConsts c = new LogParserDisplayConsts("red;background:url(x)", "", "#12");
        assertThat(c.getColorTable())
                .containsEntry(LogParserConsts.ERROR, "red")
                .containsEntry(LogParserConsts.WARNING, "orange")
                .containsEntry(LogParserConsts.INFO, "blue");
    }

    @Test
    void validation() {
        assertThat(LogParserDisplayConsts.isValidColor("orange")).isTrue();
        assertThat(LogParserDisplayConsts.isValidColor("#abcdef")).isTrue();
        assertThat(LogParserDisplayConsts.isValidColor("#abcd")).isFalse();
        assertThat(LogParserDisplayConsts.isValidColor("red\" onload=\"x")).isFalse();
        assertThat(LogParserDisplayConsts.isValidColor(null)).isFalse();
    }
}
