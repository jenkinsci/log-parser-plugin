package hudson.plugins.logparser;

import edu.umd.cs.findbugs.annotations.NonNull;
import hudson.Extension;
import hudson.model.Run;
import java.util.List;
import jenkins.model.Jenkins;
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
        String url = ((Run<?, ?>) getObject()).getUrl() + action.getUrlName() + "/";
        StaplerRequest2 req = Stapler.getCurrentRequest2();
        if (req != null) {
            return req.getContextPath() + "/" + url;
        }
        String rootUrl = Jenkins.get().getRootUrl();
        return rootUrl != null ? rootUrl + url : null;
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
            // the parsed console of a build shows the first result, as Stapler finds the first action of its URL
            LogParserAction action = target.getAction(LogParserAction.class);
            if (action == null || action.getResult() == null) {
                return List.of();
            }
            return List.of(new LogParserDetail(target, action));
        }
    }
}
