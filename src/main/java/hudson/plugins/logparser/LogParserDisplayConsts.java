package hudson.plugins.logparser;

import java.util.HashMap;
import java.util.regex.Pattern;
import org.apache.commons.text.WordUtils;

public class LogParserDisplayConsts {

    final private HashMap<String, String> colorTable = new HashMap<>();
    final private HashMap<String, String> iconTable = new HashMap<>();
    final private HashMap<String, String> linkListDisplay = new HashMap<>();
    final private HashMap<String, String> linkListDisplayPlural = new HashMap<>();

    public static final String DEFAULT_COLOR = "blue";
    public static final String DEFAULT_COLOR_ERROR = "red";
    public static final String DEFAULT_COLOR_WARNING = "orange";
    public static final String DEFAULT_COLOR_INFO = "blue";

    // CSS color name or hex code. Strict on purpose: the value ends up in a style attribute.
    private static final Pattern COLOR_PATTERN = Pattern.compile("[a-zA-Z]+|#(?:[0-9a-fA-F]{3}|[0-9a-fA-F]{6})");

    public static final String DEFAULT_ICON = "blue.gif";

    public static String getDefaultLinkListDisplay(String status) {
        return WordUtils.capitalize(status);
    }

    public static String getDefaultLinkListDisplayPlural(String status) {
        return getDefaultLinkListDisplay(status) + "s";
    }

    public static boolean isValidColor(String color) {
        return color != null && COLOR_PATTERN.matcher(color.trim()).matches();
    }

    /** Returns the trimmed color if valid, otherwise the given default. */
    static String colorOrDefault(String color, String defaultColor) {
        return isValidColor(color) ? color.trim() : defaultColor;
    }

    public LogParserDisplayConsts() {
        this(null, null, null);
    }

    public LogParserDisplayConsts(String colorError, String colorWarning, String colorInfo) {
        // Color of each status
        colorTable.put(LogParserConsts.ERROR, colorOrDefault(colorError, DEFAULT_COLOR_ERROR));
        colorTable.put(LogParserConsts.WARNING, colorOrDefault(colorWarning, DEFAULT_COLOR_WARNING));
        colorTable.put(LogParserConsts.INFO, colorOrDefault(colorInfo, DEFAULT_COLOR_INFO));
        colorTable.put(LogParserConsts.START, "blue");
        colorTable.put(LogParserConsts.DEBUG, "grey");

        // Icon for each status in the summary
        iconTable.put(LogParserConsts.ERROR, "red.gif");
        iconTable.put(LogParserConsts.WARNING, "yellow.gif");
        iconTable.put(LogParserConsts.INFO, "blue.gif");
        iconTable.put(LogParserConsts.DEBUG, "gray.gif");

        // How to display in link summary html
        linkListDisplay.put(LogParserConsts.ERROR, "Error");
        linkListDisplay.put(LogParserConsts.WARNING, "Warning");
        linkListDisplay.put(LogParserConsts.INFO, "Info");
        linkListDisplay.put(LogParserConsts.DEBUG, "Debug");

        linkListDisplayPlural.put(LogParserConsts.ERROR, "Errors");
        linkListDisplayPlural.put(LogParserConsts.WARNING, "Warnings");
        linkListDisplayPlural.put(LogParserConsts.INFO, "Infos");
        linkListDisplayPlural.put(LogParserConsts.DEBUG, "Debugs");
    }

    public HashMap<String, String> getColorTable() {
        return colorTable;
    }

    public HashMap<String, String> getIconTable() {
        return iconTable;
    }

    public HashMap<String, String> getLinkListDisplay() {
        return linkListDisplay;
    }

    public HashMap<String, String> getLinkListDisplayPlural() {
        return linkListDisplayPlural;
    }

}
