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
 * The trend of the parsed console on the job page. With the new job page and the new build page, the job page has no
 * trend: the trends of a build show it, see {@link LogParserTrendChartProvider}.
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
    void trendMapLinksToParsedConsole() throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login("alice")) {
            String map = wc.goTo("job/p/2/parsed_console/graphMap?rel=../../", null)
                    .getWebResponse()
                    .getContentAsString();
            assertThat(map).contains("../../1/parsed_console/").doesNotContain("testReport");
        }
    }

    private HtmlPage jobPage(String user) throws Exception {
        try (JenkinsRule.WebClient wc = j.createWebClient().withJavaScriptEnabled(false).login(user)) {
            return wc.getPage(job);
        }
    }
}
