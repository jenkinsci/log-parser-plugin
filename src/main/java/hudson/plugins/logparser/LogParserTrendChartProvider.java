package hudson.plugins.logparser;

import edu.hm.hafner.echarts.Build;
import edu.hm.hafner.echarts.BuildResult;
import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.LineSeries;
import edu.hm.hafner.echarts.LinesChartModel;
import edu.hm.hafner.echarts.LinesDataSet;
import edu.hm.hafner.echarts.SeriesBuilder;
import hudson.model.Run;
import io.jenkins.plugins.echarts.JenkinsPalette;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.jenkinsci.plugins.variant.OptionalExtension;

/**
 * The trend of the errors, warnings and infos of the parsed console in the trends of a build, if the publisher shows
 * graphs. The classic job page shows the same trend, see {@code LogParserProjectAction/floatingBox.jelly}.
 */
@OptionalExtension(requirePlugins = "metrics-aggregation")
public class LogParserTrendChartProvider extends TrendChartProvider {

    static final String ID = "log-parser";
    static final String CHART_ID = "totals";

    static final String ERRORS = "errors";
    static final String WARNINGS = "warnings";
    static final String INFOS = "infos";

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public String getDisplayName() {
        return Messages.LogParserTrendChartProvider_DisplayName();
    }

    @Override
    public List<TrendChartDefinition> createCharts(Run<?, ?> run) {
        LogParserAction action = run.getAction(LogParserAction.class);
        if (action == null || !action.isShowGraphs() || action.getResult() == null) {
            return List.of();
        }
        return List.of(new TrendChartDefinition(
                        CHART_ID,
                        Messages.LogParserTrendChartProvider_Totals(),
                        configuration -> createModel(run, configuration))
                .withUrl(LogParserAction.getUrlNameStat()));
    }

    static LinesChartModel createModel(Run<?, ?> run, ChartModelConfiguration configuration) {
        LinesDataSet dataSet = new TotalsSeriesBuilder().createDataSet(configuration, () -> new History(run));
        LinesChartModel model = new LinesChartModel(dataSet);
        model.addSeries(
                series(dataSet, ERRORS, Messages.LogParserTrendChartProvider_Errors(), JenkinsPalette.RED),
                series(dataSet, WARNINGS, Messages.LogParserTrendChartProvider_Warnings(), JenkinsPalette.YELLOW),
                series(dataSet, INFOS, Messages.LogParserTrendChartProvider_Infos(), JenkinsPalette.BLUE));
        return model;
    }

    private static LineSeries series(LinesDataSet dataSet, String id, String name, JenkinsPalette color) {
        LineSeries series = new LineSeries(
                name, color.normal(), LineSeries.StackedMode.STACKED, LineSeries.FilledMode.FILLED);
        if (dataSet.getDataSetIds().contains(id)) {
            series.addAll(dataSet.getSeries(id));
        }
        return series;
    }

    private static final class TotalsSeriesBuilder extends SeriesBuilder<LogParserResult> {
        @Override
        protected Map<String, Integer> computeSeries(LogParserResult result) {
            if (result.getFailedToParseError() != null) {
                return new LinkedHashMap<>();
            }
            Map<String, Integer> series = new LinkedHashMap<>();
            series.put(ERRORS, result.getTotalErrors());
            series.put(WARNINGS, result.getTotalWarnings());
            series.put(INFOS, result.getTotalInfos());
            return series;
        }
    }

    /**
     * The results of the parsed console of a build and of the builds before it, newest first. The builds are loaded
     * as the chart asks for them.
     */
    private static final class History implements Iterator<BuildResult<LogParserResult>> {
        private Run<?, ?> next;

        History(Run<?, ?> run) {
            next = withResult(run);
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public BuildResult<LogParserResult> next() {
            if (next == null) {
                throw new NoSuchElementException();
            }
            Run<?, ?> run = next;
            next = withResult(run.getPreviousBuild());
            Build build = new Build(run.getNumber(), run.getDisplayName(), (int) (run.getTimeInMillis() / 1000));
            return new BuildResult<>(build, run.getAction(LogParserAction.class).getResult());
        }

        private static Run<?, ?> withResult(Run<?, ?> start) {
            for (Run<?, ?> run = start; run != null; run = run.getPreviousBuild()) {
                LogParserAction action = run.getAction(LogParserAction.class);
                if (action != null && action.getResult() != null) {
                    return run;
                }
            }
            return null;
        }
    }
}
