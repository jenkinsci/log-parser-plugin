package hudson.plugins.logparser;

import hudson.model.User;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.HtmlPage;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The trend of the parsed console on the job page and on the parsed console of a build. With the new build page and
 * Metrics Aggregation, the trends of a build show it, see {@link LogParserTrendChartProvider}, so neither the job page
 * nor the parsed console does.
 */
@WithJenkins
class LogParserTrendOnNewPagesTest {

    private JenkinsRule j;

    private WorkflowJob job;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("classic", true);
        User.getById("newjob", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-job-page.flag", "true")));
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(
                        Map.of("new-job-page.flag", "true", "new-build-page.flag", "true")));

        job = j.createProject(WorkflowJob.class, "p");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\n'\n"
                        + "echo 'ERROR x'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true, showGraphs: true }", true));
        j.buildAndAssertSuccess(job);
        j.buildAndAssertSuccess(job);
    }

    @Test
    void newJobAndBuildPagesHaveNoTrend() throws Exception {
        assertThat(jobPage("alice").asXml()).doesNotContain("Log Parser Trend").doesNotContain("logparser/trend");
    }

    @Test
    void newJobPageWithClassicBuildPageShowsTrend() throws Exception {
        assertThat(jobPage("newjob").asXml()).contains("Log Parser Trend").contains("logparser/trend");
    }

    @Test
    void classicJobPageShowsTrend() throws Exception {
        assertThat(jobPage("classic").asXml()).contains("Log Parser Trend").contains("logparser/trend");
    }

    @Test
    void parsedConsoleHasNoTrendWhenTrendsOfBuildShowIt() throws Exception {
        assertThat(parsedConsole("alice").asXml()).doesNotContain("Log Parser Trend");
    }

    @Test
    void parsedConsoleShowsTrendWithClassicBuildPage() throws Exception {
        assertThat(parsedConsole("classic").asXml())
                .contains("Log Parser Trend")
                .contains("src=\"graph?rel=../../\"");
        assertThat(parsedConsole("newjob").asXml()).contains("Log Parser Trend");
    }

    @Test
    void parsedConsoleOfFirstBuildHasNoTrend() throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login("classic")) {
            assertThat(wc.getPage(job.getBuildByNumber(1), "parsed_console/").asXml())
                    .doesNotContain("Log Parser Trend");
        }
    }

    @Test
    void parsedConsoleWithoutGraphsHasNoTrend() throws Exception {
        WorkflowJob noGraphs = j.createProject(WorkflowJob.class, "no-graphs");
        noGraphs.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\n'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true }", true));
        j.buildAndAssertSuccess(noGraphs);
        j.buildAndAssertSuccess(noGraphs);
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login("classic")) {
            assertThat(wc.getPage(noGraphs.getLastBuild(), "parsed_console/").asXml())
                    .doesNotContain("Log Parser Trend");
        }
    }

    @Test
    void trendsOfBuildNeedMetricsAggregation() {
        assertThat(job.getLastBuild().getAction(LogParserAction.class).isTrendInTrendsOfBuild()).isTrue();
    }

    @Test
    void trendMapLinksToParsedConsole() throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login("alice")) {
            String map = wc.goTo("job/p/2/parsed_console/graphMap?rel=../../", null)
                    .getWebResponse()
                    .getContentAsString();
            assertThat(map).contains("../../1/parsed_console/").doesNotContain("testReport");
        }
    }

    private HtmlPage parsedConsole(String user) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(job.getLastBuild(), "parsed_console/");
        }
    }

    private HtmlPage jobPage(String user) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(job);
        }
    }
}
