package hudson.plugins.logparser;

import hudson.model.Action;
import hudson.plugins.logparser.action.LogParserProjectAction;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@WithJenkins
class PipelineShowGraphsTest {

    private static List<LogParserProjectAction> projectActions(WorkflowJob job) {
        return job.getAllActions().stream()
                .filter(LogParserProjectAction.class::isInstance)
                .map(LogParserProjectAction.class::cast)
                .toList();
    }

    @Test
    void showGraphsAddsProjectActionToPipelineJob(JenkinsRule j) throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "p");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\n'\n"
                        + "echo 'ERROR x'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true, showGraphs: true }", true));
        j.buildAndAssertSuccess(job);
        assertThat(projectActions(job)).hasSize(1);
        j.buildAndAssertSuccess(job);
        try (JenkinsRule.WebClient wc = j.createWebClient()) {
            String html = wc.getPage(job).getWebResponse().getContentAsString();
            assertThat(html).contains("Log Parser Trend");
            wc.goTo("job/p/logparser/trend", "image/png");
        }
    }

    @Test
    void noProjectActionWithoutShowGraphs(JenkinsRule j) throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "q");
        job.setDefinition(new CpsFlowDefinition(
                "node { writeFile file: 'rules.txt', text: 'error /ERROR/\\n'\n"
                        + "logParser projectRulePath: 'rules.txt', useProjectRule: true }", true));
        j.buildAndAssertSuccess(job);
        assertThat(projectActions(job)).isEmpty();
    }

    @Test
    void globalRuleSnippetWithoutProjectRulePathIsAccepted(JenkinsRule j) throws Exception {
        WorkflowJob job = j.createProject(WorkflowJob.class, "r");
        job.setDefinition(new CpsFlowDefinition(
                "node { logParser parsingRulesPath: '/nonexistent/rules', useProjectRule: false }", true));
        // must not fail with "Missing required parameter: projectRulePath"
        j.assertBuildStatusSuccess(job.scheduleBuild2(0));
    }
}
