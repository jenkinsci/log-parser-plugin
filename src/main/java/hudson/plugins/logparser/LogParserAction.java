package hudson.plugins.logparser;

import hudson.Functions;
import hudson.PluginWrapper;
import hudson.model.Action;
import hudson.model.AbstractBuild;
import hudson.model.Item;
import hudson.model.Job;
import hudson.model.Run;
import hudson.plugins.logparser.action.LogParserProjectAction;
import hudson.util.Area;
import hudson.util.ChartUtil;
import hudson.util.ColorPalette;
import hudson.util.DataSetBuilder;
import hudson.util.ShiftedCategoryAxis;
import hudson.util.StackedAreaRenderer2;

import jenkins.model.Jenkins;
import jenkins.tasks.SimpleBuildStep;

import java.awt.Color;
import java.io.File;
import java.io.IOException;

import java.util.Collection;
import java.util.Collections;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletResponse;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.StackedAreaRenderer;
import org.jfree.data.category.CategoryDataset;
import org.jfree.ui.RectangleInsets;
import org.kohsuke.accmod.Restricted;
import org.kohsuke.accmod.restrictions.NoExternalUse;
import org.kohsuke.stapler.StaplerRequest;
import org.kohsuke.stapler.StaplerResponse;
import org.kohsuke.stapler.verb.GET;

public class LogParserAction implements Action, SimpleBuildStep.LastBuildAction {

    final private Run<?, ?> build;
    final private LogParserResult result;
    final private boolean showGraphs;

    private static String urlName = "parsed_console";

    @Deprecated
    public LogParserAction(final AbstractBuild<?, ?> build, final LogParserResult result, final boolean showGraphs) {
        this((Run<?, ?>) build, result, showGraphs);
    }

    public LogParserAction(final Run<?, ?> build, final LogParserResult result, final boolean showGraphs) {
        this.build = build;
        this.result = result;
        this.showGraphs = showGraphs;
    }

    /**
     * Whether the trend of the parsed console is shown, on the job page and in the trends of a build.
     */
    public boolean isShowGraphs() {
        return showGraphs;
    }

    /**
     * Whether the trends of a build on the new build page show the trend of the parsed console, see
     * {@link LogParserTrendChartProvider}, which needs the Metrics Aggregation plugin.
     */
    @Restricted(NoExternalUse.class)
    public boolean isTrendInTrendsOfBuild() {
        PluginWrapper plugin = Jenkins.get().getPluginManager().getPlugin("metrics-aggregation");
        return plugin != null && plugin.isActive();
    }

    public Collection<? extends Action> getProjectActions() {
        if (showGraphs) {
            final Job<?, ?> job = build.getParent();
            return Collections.singleton(new LogParserProjectAction(job));
        } else {
            return Collections.emptyList();
        }
    }

    @Override
    public String getIconFileName() {
        return "clipboard.gif";
    }

    @Override
    public String getDisplayName() {
        return "Console Output (parsed)";
    }

    @Override
    public String getUrlName() {
        return urlName;
    }

    public static String getUrlNameStat() {
        return urlName;
    }

    public Run<?, ?> getOwner() {
        return build;
    }

    // Used by the summary.jelly of this class to show some totals from the
    // result
    public LogParserResult getResult() {
        return result;
    }

    public LogParserAction getPreviousAction() {
        Run<?, ?> build = this.getOwner();

        while (true) {

            build = build.getPreviousBuild();

            if (build == null)
                return null;
            LogParserAction action = build.getAction(LogParserAction.class);
            if (action != null)
                return action;
        }
    }

    @GET
    public void doDynamic(final StaplerRequest req, final StaplerResponse rsp)
            throws IOException, ServletException, InterruptedException {
        build.checkPermission(Item.READ);
        final String dir = result.getHtmlLogPath();
        final String file = req.getRestOfPath();
        final String fileArray[] = file.split("/");
        final String lastFileInPath = fileArray[fileArray.length - 1];
        if (lastFileInPath.isEmpty() || lastFileInPath.equals(".") || lastFileInPath.equals("..")
                || lastFileInPath.indexOf('\\') >= 0) {
            rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        final File base = new File(dir).getCanonicalFile();
        final File f = new File(base, lastFileInPath).getCanonicalFile();
        if (!base.equals(f.getParentFile())) {
            rsp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        rsp.serveFile(req, f.toURI().toURL());

    }

    @GET
    public void doGraph(StaplerRequest req, StaplerResponse rsp)
            throws IOException {
        build.checkPermission(Item.READ);
        if (ChartUtil.awtProblemCause != null) {
            // not available. send out error message
            rsp.sendRedirect2(req.getContextPath() + "/images/headless.png");
            return;
        }

        if (req.checkIfModified(getOwner().getTimestamp(), rsp))
            return;

        ChartUtil.generateGraph(req, rsp, createChart(req, buildDataSet()),
                calcDefaultSize());
    }

    @GET
    public void doGraphMap(StaplerRequest req, StaplerResponse rsp)
            throws IOException {
        build.checkPermission(Item.READ);
        if (req.checkIfModified(this.getOwner().getTimestamp(), rsp))
            return;
        ChartUtil.generateClickableMap(req, rsp,
                createChart(req, buildDataSet()), calcDefaultSize());
    }

    private Area calcDefaultSize() {
        Area res = Functions.getScreenResolution();
        if (res != null && res.width <= 800)
            return new Area(250, 100);
        else
            return new Area(500, 200);
    }

    private CategoryDataset buildDataSet() {

        DataSetBuilder<String, ChartUtil.NumberOnlyBuildLabel> dsb = new DataSetBuilder<>();

        for (LogParserAction a = this; a != null; a = a.getPreviousAction()) {
            dsb.add(a.result.getTotalErrors(), "0",
                    new ChartUtil.NumberOnlyBuildLabel(a.getOwner()));
            dsb.add(a.result.getTotalWarnings(), "1",
                    new ChartUtil.NumberOnlyBuildLabel(a.getOwner()));
            dsb.add(a.result.getTotalInfos(), "2",
                    new ChartUtil.NumberOnlyBuildLabel(a.getOwner()));
            dsb.add(a.result.getTotalDebugs(), "3",
                    new ChartUtil.NumberOnlyBuildLabel(a.getOwner()));
            for (String extraTag : a.result.getExtraTags()) {
                dsb.add(a.result.getTotalCountsByExtraTag(extraTag), extraTag,
                        new ChartUtil.NumberOnlyBuildLabel(a.getOwner()));
            }
        }
        return dsb.build();
    }

    private JFreeChart createChart(StaplerRequest req, CategoryDataset dataset) {

        final String relPath = getRelPath(req);

        final JFreeChart chart = ChartFactory.createStackedAreaChart(
                null, // chart title
                null, // unused
                "count", // range axis label
                dataset, // data
                PlotOrientation.VERTICAL, // orientation
                false, // include legend
                true, // tooltips
                false // urls
                );

        // NOW DO SOME OPTIONAL CUSTOMISATION OF THE CHART...

        // set the background color for the chart...

        //final StandardLegend legend = (StandardLegend) chart.getLegend();
        //legend.setAnchor(StandardLegend.SOUTH);

        chart.setBackgroundPaint(Color.white);

        final CategoryPlot plot = chart.getCategoryPlot();

        //plot.setAxisOffset(new Spacer(Spacer.ABSOLUTE, 5.0, 5.0, 5.0, 5.0));
        plot.setBackgroundPaint(Color.WHITE);
        plot.setOutlinePaint(null);
        plot.setForegroundAlpha(0.8f);
        //plot.setDomainGridlinesVisible(true);
        //plot.setDomainGridlinePaint(Color.white);
        plot.setRangeGridlinesVisible(true);
        plot.setRangeGridlinePaint(Color.black);

        CategoryAxis domainAxis = new ShiftedCategoryAxis(null);
        plot.setDomainAxis(domainAxis);
        domainAxis.setCategoryLabelPositions(CategoryLabelPositions.UP_90);
        domainAxis.setLowerMargin(0.0);
        domainAxis.setUpperMargin(0.0);
        domainAxis.setCategoryMargin(0.0);

        final NumberAxis rangeAxis = (NumberAxis) plot.getRangeAxis();
        rangeAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());

        StackedAreaRenderer ar = new StackedAreaRenderer2() {

            private static final long serialVersionUID = 1L;

            @Override
            public String generateURL(CategoryDataset dataset, int row,
                    int column) {
                ChartUtil.NumberOnlyBuildLabel label = (ChartUtil.NumberOnlyBuildLabel) dataset
                        .getColumnKey(column);
                return relPath + label.getRun().getNumber() + "/" + urlName + "/";
            }

            @Override
            public String generateToolTip(CategoryDataset dataset, int row,
                    int column) {
                ChartUtil.NumberOnlyBuildLabel label = (ChartUtil.NumberOnlyBuildLabel) dataset
                        .getColumnKey(column);
                LogParserResult result = label.getRun().getAction(LogParserAction.class).getResult();
                switch (row) {
                case 0:
                    return "Errors: " + result.getTotalErrors();
                case 1:
                    return "Warnings: " + result.getTotalWarnings();
                case 2:
                    return "Infos: " + result.getTotalInfos();
                default:
                    return "Debugs: " + result.getTotalDebugs();
                }
            }
        };
        plot.setRenderer(ar);
        ar.setSeriesPaint(0, ColorPalette.RED);    // error
        ar.setSeriesPaint(1, ColorPalette.YELLOW); // warning
        ar.setSeriesPaint(2, ColorPalette.BLUE);   // info
        ar.setSeriesPaint(3, ColorPalette.GREY);   // debug

        // crop extra space around the graph
        plot.setInsets(new RectangleInsets(0, 0, 0, 5.0));

        return chart;
    }

    private String getRelPath(StaplerRequest req) {
        String relPath = req.getParameter("rel");
        if (relPath == null)
            return "";
        return relPath;
    }

}
