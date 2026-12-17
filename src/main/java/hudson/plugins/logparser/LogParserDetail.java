package hudson.plugins.logparser;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Run;
import java.util.List;
import jenkins.model.details.Detail;
import jenkins.model.details.DetailFactory;
import org.kohsuke.stapler.Stapler;
import org.kohsuke.stapler.StaplerRequest2;

/**
 * The totals of the parsed console of a build, linking to the parsed console, in the details of the new build page.
 * The classic build page shows them in the {@code summary.jelly} of the {@link LogParserAction}.
 */
public class LogParserDetail extends Detail {

    private final LogParserAction action;

    LogParserDetail(Run<?, ?> run, LogParserAction action) {
        super(run);
        this.action = action;
    }

    @Override
    public String getIconClassName() {
        return "symbol-document-text";
    }

    @Override
    public String getDisplayName() {
        LogParserResult result = action.getResult();
        if (result == null) {
            return null;
        }
        if (result.getFailedToParseError() != null) {
            return Messages.LogParserDetail_Failed();
        }
        return Messages.LogParserDetail_Totals(result.getTotalErrors(), result.getTotalWarnings());
    }

    @Override
    public String getLink() {
        StaplerRequest2 req = Stapler.getCurrentRequest2();
        String contextPath = req != null ? req.getContextPath() : "";
        return contextPath + "/" + ((Run<?, ?>) getObject()).getUrl() + action.getUrlName() + "/";
    }

    @Extension
    public static final class Factory extends DetailFactory<Run> {
        @Override
        public Class<Run> type() {
            return Run.class;
        }

        @NonNull
        @Override
        public List<? extends Detail> createFor(@NonNull Run target) {
            Run<?, ?> run = target;
            return run.getActions(LogParserAction.class).stream()
                    .filter(action -> action.getResult() != null)
                    .map(action -> new LogParserDetail(run, action))
                    .toList();
        }
    }
}
