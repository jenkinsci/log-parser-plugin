package hudson.plugins.logparser;

import hudson.model.User;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.html.HtmlPage;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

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
        assumeTrue(hasNewBuildPage(), "Jenkins has the new build page");
        WorkflowRun b = buildWithErrorsAndWarnings();

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(linksToParsedConsole(page)).containsExactly("2 errors, 1 warning");
        }
    }

    @Test
    void newBuildPageShowsOneDetailForSeveralResults() throws Exception {
        assumeTrue(hasNewBuildPage(), "Jenkins has the new build page");
        WorkflowJob job = j.createProject(WorkflowJob.class, "twice");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\n'\n"
                        + "echo 'ERROR one'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true\n"
                        + "echo 'ERROR two'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true }", true));
        WorkflowRun b = j.buildAndAssertSuccess(job);
        assertThat(b.getActions(LogParserAction.class)).hasSize(2);

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            // the totals of the first result, which the parsed console shows
            assertThat(linksToParsedConsole(page)).containsExactly("1 error, 0 warnings");
        }
    }

    @Test
    void newBuildPageShowsFailedParsingAsDetail() throws Exception {
        assumeTrue(hasNewBuildPage(), "Jenkins has the new build page");
        WorkflowJob job = j.createProject(WorkflowJob.class, "failed");
        job.setDefinition(new CpsFlowDefinition(
                "node { logParser projectRulePath: 'missing.txt', useProjectRule: true }", true));
        WorkflowRun b = job.scheduleBuild2(0).get();

        try (JenkinsRule.WebClient wc = webClient("alice")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(linksToParsedConsole(page)).containsExactly("Log parsing has failed");
        }
    }

    @Test
    void classicBuildPageShowsTotalsAsSummary() throws Exception {
        WorkflowRun b = buildWithErrorsAndWarnings();

        try (JenkinsRule.WebClient wc = webClient("classic")) {
            HtmlPage page = wc.goTo(b.getUrl());
            assertThat(page.asNormalizedText()).contains("2 errors, 1 warning");
            assertThat(linksToParsedConsole(page)).doesNotContain("2 errors, 1 warning");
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

    /**
     * The texts of the links to the parsed console of the build, other than the link of the side panel.
     */
    private static List<String> linksToParsedConsole(HtmlPage page) {
        return page.getAnchors().stream()
                .filter(a -> a.getHrefAttribute().endsWith("/parsed_console/"))
                .map(a -> a.getTextContent().strip())
                .filter(text -> !text.equals("Console Output (parsed)"))
                .toList();
    }

    private static boolean hasNewBuildPage() {
        try {
            Class.forName("jenkins.model.experimentalflags.NewBuildPageUserExperimentalFlag");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    private JenkinsRule.WebClient webClient(String user) throws Exception {
        return j.createWebClient().withJavaScriptEnabled(false).login(user);
    }
}
