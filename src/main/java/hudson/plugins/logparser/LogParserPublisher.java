package hudson.plugins.logparser;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import hudson.Extension;
import hudson.FilePath;
import hudson.Launcher;
import hudson.Util;
import hudson.model.AbstractProject;
import hudson.model.Result;
import hudson.model.Run;
import hudson.model.TaskListener;
import hudson.tasks.BuildStepDescriptor;
import hudson.tasks.BuildStepMonitor;
import hudson.tasks.Publisher;
import hudson.tasks.Recorder;
import hudson.util.FormValidation;
import hudson.util.ListBoxModel;
import jenkins.model.Jenkins;
import jenkins.tasks.SimpleBuildStep;
import net.sf.json.JSONObject;
import org.jenkinsci.Symbol;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.DataBoundConstructor;
import org.kohsuke.stapler.DataBoundSetter;
import org.kohsuke.stapler.QueryParameter;
import org.kohsuke.stapler.StaplerRequest;
import org.kohsuke.stapler.verb.POST;

import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LogParserPublisher extends Recorder implements SimpleBuildStep, Serializable {
    static final String NULL_PARSING_RULES = "Path to global parsing rules is null";
    private static final long serialVersionUID = 1L;
    public boolean unstableOnWarning;
    public boolean failBuildOnError;
    public boolean showGraphs;
    public boolean deduplicate;
    public String parsingRulesPath = null;
    public boolean useProjectRule;
    public String projectRulePath = null;

    /**
     * Create new LogParserPublisher.
     *
     * @param unstableOnWarning mark build unstable if warnings found.
     * @param failBuildOnError  mark build failed if errors found.
     * @param showGraphs        show graphs on job page.
     * @param parsingRulesPath  path to the global parsing rules.
     * @param useProjectRule    true if we use a project specific rule.
     * @param projectRulePath   path to project specific rules relative to
     *                          workspace root.
     */
    @Deprecated
    @SuppressFBWarnings(value = "PA_PUBLIC_PRIMITIVE_ATTRIBUTE", justification = "Backwards compatibility")
    private LogParserPublisher(final boolean unstableOnWarning,
                               final boolean failBuildOnError, final boolean showGraphs,
                               final String parsingRulesPath, final boolean useProjectRule,
                               final String projectRulePath) {

        this.unstableOnWarning = unstableOnWarning;
        this.failBuildOnError = failBuildOnError;
        this.showGraphs = showGraphs;
        this.parsingRulesPath = parsingRulesPath;
        this.useProjectRule = useProjectRule;
        this.projectRulePath = projectRulePath;
    }

    /**
     * Create a publisher with no required arguments; rule source is configured via the setters,
     * so Pipeline snippets only need to name the options they use.
     */
    @DataBoundConstructor
    public LogParserPublisher() {
        super();
    }

    @DataBoundSetter
    public void setUseProjectRule(boolean useProjectRule) {
        this.useProjectRule = useProjectRule;
    }

    @DataBoundSetter
    public void setProjectRulePath(String projectRulePath) {
        this.projectRulePath = Util.fixEmpty(projectRulePath);
    }

    @DataBoundSetter
    public void setParsingRulesPath(String parsingRulesPath) {
        this.parsingRulesPath = Util.fixEmpty(parsingRulesPath);
    }

    public LogParserPublisher(boolean useProjectRule, String projectRulePath, String parsingRulesPath) {
        super();
        if (useProjectRule) {
            this.projectRulePath = Util.fixEmpty(projectRulePath);
            this.parsingRulesPath = null;
        } else {
            this.parsingRulesPath = Util.fixEmpty(parsingRulesPath);
            this.projectRulePath = null;
        }
        this.useProjectRule = useProjectRule;
    }

    @DataBoundSetter
    public void setUnstableOnWarning(boolean unstableOnWarning) {
        this.unstableOnWarning = unstableOnWarning;
    }

    @DataBoundSetter
    public void setFailBuildOnError(boolean failBuildOnError) {
        this.failBuildOnError = failBuildOnError;
    }

    @DataBoundSetter
    public void setDeduplicate(boolean deduplicate) {
        this.deduplicate = deduplicate;
    }

    @DataBoundSetter
    public void setShowGraphs(boolean showGraphs) {
        this.showGraphs = showGraphs;
    }

    @Override
    public void perform(Run<?, ?> build, FilePath workspace, Launcher launcher, TaskListener listener) throws
            InterruptedException, IOException {

        final Logger logger = Logger.getLogger(getClass().getName());
        LogParserResult result = new LogParserResult();
        try {
            // Create a parser with the parsing rules as configured : colors, regular expressions, etc.
            boolean preformattedHtml = !((DescriptorImpl) getDescriptor()).getLegacyFormatting();
            final FilePath parsingRulesFile;
            if (useProjectRule) {
                parsingRulesFile = new FilePath(workspace, projectRulePath);
            } else if (parsingRulesPath == null) {
                logger.log(Level.SEVERE, LogParserConsts.CANNOT_PARSE + build, NULL_PARSING_RULES);
                result.setFailedToParseError(NULL_PARSING_RULES);
                build.setResult(Result.ABORTED);
                build.addAction(new LogParserAction(build, result, showGraphs));
                return;
            } else {
                parsingRulesFile = new FilePath(new File(parsingRulesPath));
            }
            final DescriptorImpl descriptor = (DescriptorImpl) getDescriptor();
            final LogParserDisplayConsts displayConsts = new LogParserDisplayConsts(
                    descriptor.getColorError(), descriptor.getColorWarning(), descriptor.getColorInfo());
            final LogParserParser parser = new LogParserParser(parsingRulesFile, preformattedHtml, launcher.getChannel(), displayConsts);
            parser.setDeduplicate(deduplicate);
            // Parse the build's log according to these rules and get the result
            result = parser.parseLog(build);

            // Mark build as failed/unstable if necessary
            if (this.failBuildOnError && result.getTotalErrors() > 0) {
                build.setResult(Result.FAILURE);
            } else if (this.unstableOnWarning && result.getTotalWarnings() > 0) {
                build.setResult(Result.UNSTABLE);
            }
        } catch (IOException e) {
            // Failure to parse should not fail the build - but should be
            // handled as a serious error.
            // This should catch all process problems during parsing, including
            // parser file not found..
            logger.log(Level.SEVERE, LogParserConsts.CANNOT_PARSE + build, e);
            result.setFailedToParseError(e.toString());
        } catch (InterruptedException e) {
            logger.log(Level.SEVERE, LogParserConsts.CANNOT_PARSE + build, e);
            result.setFailedToParseError(e.toString());
            build.setResult(Result.ABORTED);
        }

        // Add an action created with the above results
        final LogParserAction action = new LogParserAction(build, result, showGraphs);
        build.addAction(action);
    }

    @Override
    public BuildStepDescriptor<Publisher> getDescriptor() {
        return Jenkins.get().getDescriptorByType(LogParserPublisher.DescriptorImpl.class);
    }

    @Extension @Symbol("logParser")
    public static final class DescriptorImpl extends
            BuildStepDescriptor<Publisher> {

        private List<ParserRuleFile> parsingRulesGlobal = new ArrayList<>();
        private boolean useLegacyFormatting = false;
        private String colorError = LogParserDisplayConsts.DEFAULT_COLOR_ERROR;
        private String colorWarning = LogParserDisplayConsts.DEFAULT_COLOR_WARNING;
        private String colorInfo = LogParserDisplayConsts.DEFAULT_COLOR_INFO;

        public DescriptorImpl() {
            super(LogParserPublisher.class);
            load();
        }

        @Override
        public String getDisplayName() {
            return "Console output (build log) parsing";
        }

        @Override
        public String getHelpFile() {
            return "/plugin/log-parser/help.html";
        }

        @Override
        public boolean isApplicable(
                final Class<? extends AbstractProject> jobType) {
            return true;
        }

        public List<ParserRuleFile> getParsingRulesGlobal() {
            return parsingRulesGlobal;
        }

        @DataBoundSetter
        public void setParsingRulesGlobal(List<ParserRuleFile> parsingRulesChoices) {
            this.parsingRulesGlobal = parsingRulesChoices;
        }

        public boolean getLegacyFormatting() {
            return useLegacyFormatting;
        }

        @DataBoundSetter
        public void setLegacyFormatting(boolean useLegacyFormatting) {
            this.useLegacyFormatting = useLegacyFormatting;
        }

        @Restricted(NoExternalUse.class)
        public String getColorError() {
            return LogParserDisplayConsts.colorOrDefault(colorError, LogParserDisplayConsts.DEFAULT_COLOR_ERROR);
        }

        @DataBoundSetter
        public void setColorError(String colorError) {
            this.colorError = colorError;
        }

        @Restricted(NoExternalUse.class)
        public String getColorWarning() {
            return LogParserDisplayConsts.colorOrDefault(colorWarning, LogParserDisplayConsts.DEFAULT_COLOR_WARNING);
        }

        @DataBoundSetter
        public void setColorWarning(String colorWarning) {
            this.colorWarning = colorWarning;
        }

        @Restricted(NoExternalUse.class)
        public String getColorInfo() {
            return LogParserDisplayConsts.colorOrDefault(colorInfo, LogParserDisplayConsts.DEFAULT_COLOR_INFO);
        }

        @DataBoundSetter
        public void setColorInfo(String colorInfo) {
            this.colorInfo = colorInfo;
        }

        private static FormValidation validateColor(String value) {
            if (value == null || value.isEmpty() || LogParserDisplayConsts.isValidColor(value)) {
                return FormValidation.ok();
            }
            return FormValidation.error("Please enter a CSS color name or a hex code like #db7400");
        }

        @POST
        public FormValidation doCheckColorError(@QueryParameter String value) {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);
            return validateColor(value);
        }

        @POST
        public FormValidation doCheckColorWarning(@QueryParameter String value) {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);
            return validateColor(value);
        }

        @POST
        public FormValidation doCheckColorInfo(@QueryParameter String value) {
            Jenkins.get().checkPermission(Jenkins.ADMINISTER);
            return validateColor(value);
        }

        @Override
        public boolean configure(final StaplerRequest req, final JSONObject json)
                throws FormException {
            useLegacyFormatting = false;
            colorError = LogParserDisplayConsts.DEFAULT_COLOR_ERROR;
            colorWarning = LogParserDisplayConsts.DEFAULT_COLOR_WARNING;
            colorInfo = LogParserDisplayConsts.DEFAULT_COLOR_INFO;
            parsingRulesGlobal = new ArrayList<>();
            req.bindJSON(this, json);
            save();
            return true;
        }

        public ListBoxModel doFillParsingRulesPathItems() {
            ListBoxModel items = new ListBoxModel();
            for (ParserRuleFile file : parsingRulesGlobal) {
                items.add(file.getName(), file.getPath());
            }
            return items;
        }
    }

    public BuildStepMonitor getRequiredMonitorService() {
        return BuildStepMonitor.NONE;
    }

    /*
     * This is read by the config.jelly : ${instance.parserRuleChoices} and
     * displays the available choices of parsing rules which were configured in
     * the global configurations
     */
    public List<ParserRuleFile> getParserRuleChoices() {
        // Get the descriptor which holds the global configurations and extract
        // the available parsing rules from there
        return ((DescriptorImpl) this.getDescriptor()).getParsingRulesGlobal();
    }
}
