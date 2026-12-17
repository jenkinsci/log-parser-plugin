package hudson.plugins.logparser;

import hudson.model.User;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.HtmlAnchor;
import org.htmlunit.html.HtmlPage;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The totals of the parsed console are a detail of the new build page, and a summary of the classic build page.
 */
@WithJenkins
class LogParserDetailTest {

    private JenkinsRule j;

    @BeforeEach
    void setUp(JenkinsRule rule) throws Exception {
        j = rule;
        j.jenkins.setSecurityRealm(j.createDummySecurityRealm());
        User.getById("classic", true);
        User.getById("alice", true)
                .addProperty(new UserExperimentalFlagsProperty(Map.of("new-build-page.flag", "true")));
    }

    @Test
    void newBuildPageShowsTotalsAsDetail() throws Exception {
        WorkflowRun b = buildWithErrorsAndWarnings();

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            // the summary of the classic build page
            assertThat(page.asNormalizedText()).doesNotContain("2 errors, 1 warnings");
            HtmlAnchor detail = page.querySelector("a[class$='details__item'][href$='/parsed_console/']");
            assertThat(detail).isNotNull();
            assertThat(detail.getTextContent().strip()).isEqualTo("2 errors, 1 warning");
        }
    }

    @Test
    void newBuildPageShowsFailedParsingAsDetail() throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "failed");
        job.setDefinition(new CpsFlowDefinition(
                "node { logParser projectRulePath: 'missing.txt', useProjectRule: true }", true));
        WorkflowRun b = job.scheduleBuild2(0).get();

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            HtmlAnchor detail = page.querySelector("a[class$='details__item'][href$='/parsed_console/']");
            assertThat(detail).isNotNull();
            assertThat(detail.getTextContent().strip()).isEqualTo("Log parsing has failed");
        }
    }

    @Test
    void classicBuildPageShowsTotalsAsSummary() throws Exception {
        WorkflowRun b = buildWithErrorsAndWarnings();

        try (JenkinsRule.WebClient wc = webClient("classic")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(page.asNormalizedText()).contains("2 errors, 1 warnings");
        }
    }

    private WorkflowRun buildWithErrorsAndWarnings() throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "p");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\nwarning /WARNING/\\n'\n"
                        + "echo 'ERROR one'\n"
                        + "echo 'ERROR two'\n"
                        + "echo 'WARNING three'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true }", true));
        return j.buildAndAssertSuccess(job);
    }

    private JenkinsRule.WebClient webClient(String user) throws Exception {
        return j.createWebClient().withJavaScriptEnabled(false).login(user);
    }
}
