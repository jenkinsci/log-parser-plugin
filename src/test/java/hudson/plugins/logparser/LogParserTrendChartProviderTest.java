package hudson.plugins.logparser;

import edu.hm.hafner.echarts.ChartModelConfiguration;
import edu.hm.hafner.echarts.LineSeries;
import edu.hm.hafner.echarts.LinesChartModel;
import hudson.ExtensionList;
import io.jenkins.plugins.metrics.model.TrendChartDefinition;
import io.jenkins.plugins.metrics.model.TrendChartProvider;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The trend of the parsed console in the trends of a build.
 */
@WithJenkins
class LogParserTrendChartProviderTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) {
        j = rule;
    }

    @Test
    void providerIsRegistered() {
        assertThat(ExtensionList.lookup(TrendChartProvider.class))
                .hasAtLeastOneElementOfType(LogParserTrendChartProvider.class);
    }

    @Test
    void chartOfBuildWithParsedConsole() throws Exception {
        WorkflowJob job = job("p", true);
        j.buildAndAssertSuccess(job);
        j.buildAndAssertSuccess(job);
        WorkflowRun last = j.buildAndAssertSuccess(job);

        List<TrendChartDefinition> charts = new LogParserTrendChartProvider().createCharts(last);

        assertThat(charts).singleElement().satisfies(chart -> {
            assertThat(chart.getId()).isEqualTo(LogParserTrendChartProvider.CHART_ID);
            assertThat(chart.getUrl()).contains("parsed_console");
            assertThat(chart.isVisibleByDefault()).isTrue();
            assertThat(chart.createModel(new ChartModelConfiguration()))
                    .contains("\"Errors\"", "\"Warnings\"", "\"Infos\"");
        });

        LinesChartModel model = LogParserTrendChartProvider.createModel(last, new ChartModelConfiguration());
        assertThat(model.getBuildNumbers()).containsExactly(1, 2, 3);
        assertThat(model.getSeries()).extracting(LineSeries::getName).containsExactly("Errors", "Warnings", "Infos");
        assertThat(model.getSeries()).extracting(LineSeries::getData)
                .containsExactly(List.of(2, 2, 2), List.of(1, 1, 1), List.of(0, 0, 0));
    }

    @Test
    void noChartWithoutParsedConsole() throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "none");
        job.setDefinition(new CpsFlowDefinition("echo 'ERROR one'", true));

        assertThat(new LogParserTrendChartProvider().createCharts(j.buildAndAssertSuccess(job))).isEmpty();
    }

    @Test
    void noChartWithoutGraphs() throws Exception {
        WorkflowJob job = job("no-graphs", false);

        assertThat(new LogParserTrendChartProvider().createCharts(j.buildAndAssertSuccess(job))).isEmpty();
    }

    private WorkflowJob job(String name, boolean showGraphs) throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, name);
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\nwarning /WARNING/\\n'\n"
                        + "echo 'ERROR one'\n"
                        + "echo 'ERROR two'\n"
                        + "echo 'WARNING three'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true, showGraphs: " + showGraphs
                        + " }", true));
        return job;
    }
}
