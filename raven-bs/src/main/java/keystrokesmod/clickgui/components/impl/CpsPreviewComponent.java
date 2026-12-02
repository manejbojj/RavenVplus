package keystrokesmod.clickgui.components.impl;

import keystrokesmod.clickgui.ClickGuiTheme;
import keystrokesmod.module.setting.impl.CpsPreviewSetting;
import keystrokesmod.utility.RenderUtils;
import keystrokesmod.utility.Utils;
import keystrokesmod.utility.font.RavenFontRenderer;
import keystrokesmod.utility.simulation.CpsSimulation;
import keystrokesmod.utility.simulation.CpsSimulationConfig;

import java.util.List;

/**
 * Live CPS preview inside the Click Pattern Simulator card.
 *
 * It only reads the simulation state; the sampling itself lives in
 * {@link CpsSimulation}. Peak observations are drawn in a different colour and
 * the baseline band is shaded behind the history so excursions stand out.
 */
public class CpsPreviewComponent extends SettingRow {
    public static final float WIDE_ROW_HEIGHT = 135.0f;
    public static final float NARROW_ROW_HEIGHT = 155.0f;

    private static final float NARROW_WIDTH = 200.0f;
    private static final float STATS_TOP = 19.0f;
    private static final float STATS_ROW_HEIGHT = 18.0f;
    private static final float GRAPH_TOP = 47.0f;
    private static final float GRAPH_HEIGHT = 50.0f;
    private static final int PEAK_COLOR = 0xFFFF766D;
    private static final int BASELINE_COLOR = ClickGuiTheme.ACCENT;
    private static final int BASELINE_BAND = ClickGuiTheme.ACCENT_DIM;

    private final CpsPreviewSetting setting;

    public CpsPreviewComponent(CpsPreviewSetting setting, ModuleComponent moduleComponent, float o) {
        super(moduleComponent, o);
        this.setting = setting;
    }

    @Override
    public void render() {
        CpsSimulation simulation = this.setting.getSimulation();
        if (simulation == null) {
            return;
        }
        CpsSimulationConfig config = simulation.getConfig();

        float left = left();
        float right = right();
        float top = top();
        float width = Math.max(1.0f, right - left);
        boolean narrow = isNarrow(width);
        float rowHeight = getRowHeight(width);

        ClickGuiTheme.roundedRect(left - 2.0f, top, width + 4.0f, rowHeight - 2.0f,
                5.0f, ClickGuiTheme.INPUT);

        RavenFontRenderer small = ClickGuiTheme.small();
        RavenFontRenderer statValue = ClickGuiTheme.font(11.5f);

        float graphTop = top + GRAPH_TOP + (narrow ? STATS_ROW_HEIGHT : 0.0f);
        drawHeader(small, simulation, left, right, top);
        drawStats(small, statValue, simulation, left, top, width, narrow);
        drawGraph(small, simulation, config, left, graphTop, width);
        float legendTop = graphTop + GRAPH_HEIGHT + 4.0f;
        drawLegend(small, simulation, left, right, legendTop);
        drawPeakInfo(small, simulation, left, right, legendTop + 12.0f, narrow);
    }

    private void drawHeader(RavenFontRenderer small, CpsSimulation simulation,
                            float left, float right, float top) {
        String count = simulation.getObservationCount() + " obs";
        float countWidth = small.getStringWidth(count);
        float textY = ClickGuiTheme.textY(top + 4.0f, 10.0f, small);
        float maxTitleWidth = Math.max(1.0f, right - left - countWidth - 12.0f);
        ClickGuiTheme.drawTrimmed(small, this.setting.getName(), left + 4.0f, textY,
                ClickGuiTheme.ACCENT, maxTitleWidth);

        float countX = right - 4.0f - countWidth;
        small.drawString(count, countX, textY, ClickGuiTheme.TEXT_DIM, false);
    }

    private void drawStats(RavenFontRenderer labelRenderer, RavenFontRenderer valueRenderer,
                           CpsSimulation simulation, float left, float top, float width,
                           boolean narrow) {
        float statsTop = top + STATS_TOP;
        if (narrow) {
            float cellWidth = Math.max(1.0f, (width - 8.0f) / 2.0f);
            drawStat(labelRenderer, valueRenderer, "NOW", format(simulation.getCurrentCps()),
                    left + 4.0f, statsTop, cellWidth, ClickGuiTheme.ACCENT);
            drawStat(labelRenderer, valueRenderer, "AVG", format(simulation.getAverageCps()),
                    left + 4.0f + cellWidth, statsTop, cellWidth, ClickGuiTheme.TEXT_VALUE);
            drawStat(labelRenderer, valueRenderer, "HIGH", format(simulation.getHighestCps()),
                    left + 4.0f, statsTop + STATS_ROW_HEIGHT, cellWidth, PEAK_COLOR);
            drawStat(labelRenderer, valueRenderer, "LOW", format(simulation.getLowestCps()),
                    left + 4.0f + cellWidth, statsTop + STATS_ROW_HEIGHT, cellWidth,
                    ClickGuiTheme.TEXT_MUTED);
            return;
        }

        float cellWidth = Math.max(1.0f, (width - 8.0f) / 4.0f);
        drawStat(labelRenderer, valueRenderer, "CURRENT", format(simulation.getCurrentCps()),
                left + 4.0f, statsTop, cellWidth, ClickGuiTheme.ACCENT);
        drawStat(labelRenderer, valueRenderer, "AVERAGE", format(simulation.getAverageCps()),
                left + 4.0f + cellWidth, statsTop, cellWidth, ClickGuiTheme.TEXT_VALUE);
        drawStat(labelRenderer, valueRenderer, "HIGHEST", format(simulation.getHighestCps()),
                left + 4.0f + cellWidth * 2.0f, statsTop, cellWidth, PEAK_COLOR);
        drawStat(labelRenderer, valueRenderer, "LOWEST", format(simulation.getLowestCps()),
                left + 4.0f + cellWidth * 3.0f, statsTop, cellWidth, ClickGuiTheme.TEXT_MUTED);
    }

    private void drawStat(RavenFontRenderer labelRenderer, RavenFontRenderer valueRenderer,
                          String label, String value, float x, float top, float width, int valueColor) {
        ClickGuiTheme.drawTrimmed(labelRenderer, label, x,
                ClickGuiTheme.textY(top, 8.0f, labelRenderer), ClickGuiTheme.TEXT_MUTED,
                Math.max(1.0f, width - 2.0f));
        ClickGuiTheme.drawTrimmed(valueRenderer, value, x,
                ClickGuiTheme.textY(top + 8.0f, 12.0f, valueRenderer), valueColor,
                Math.max(1.0f, width - 2.0f));
    }

    private void drawGraph(RavenFontRenderer small, CpsSimulation simulation,
                           CpsSimulationConfig config, float left, float graphTop, float width) {
        float graphX = left + 4.0f;
        float graphWidth = Math.max(1.0f, width - 8.0f);
        ClickGuiTheme.roundedOutlineBox(graphX, graphTop, graphWidth, GRAPH_HEIGHT, 3.0f,
                ClickGuiTheme.INPUT, ClickGuiTheme.INPUT_BORDER);

        float innerX = graphX + 3.0f;
        float innerY = graphTop + 3.0f;
        float innerWidth = Math.max(1.0f, graphWidth - 6.0f);
        float innerHeight = GRAPH_HEIGHT - 6.0f;
        float innerBottom = innerY + innerHeight;
        double scaleMax = graphScale(simulation);

        float bandTop = cpsToY(config.getBaselineMax(), innerY, innerHeight, scaleMax);
        float bandBottom = cpsToY(config.getBaselineMin(), innerY, innerHeight, scaleMax);
        RenderUtils.drawRect(innerX, bandTop, innerX + innerWidth, Math.max(bandTop + 1.0f, bandBottom),
                BASELINE_BAND);

        for (int i = 1; i < 4; i++) {
            float y = innerBottom - innerHeight * i / 4.0f;
            RenderUtils.drawRect(innerX, y, innerX + innerWidth, y + 0.5f, ClickGuiTheme.DIVIDER);
        }

        List<CpsSimulation.Observation> history = simulation.getHistory();
        if (history.isEmpty()) {
            String waiting = "waiting for sample";
            small.drawString(waiting, innerX + (innerWidth - small.getStringWidth(waiting)) / 2.0f,
                    ClickGuiTheme.textY(innerY + innerHeight / 2.0f - 4.0f, 8.0f, small),
                    ClickGuiTheme.TEXT_DIM, false);
            return;
        }

        float slotWidth = innerWidth / (float) CpsSimulation.HISTORY_LIMIT;
        float startX = innerX + innerWidth - history.size() * slotWidth;
        for (int i = 0; i < history.size(); i++) {
            CpsSimulation.Observation observation = history.get(i);
            float x = startX + i * slotWidth;
            float y = cpsToY(observation.getCps(), innerY, innerHeight, scaleMax);
            float barWidth = Math.max(1.0f, slotWidth - 1.0f);
            int color = observation.isPeak() ? PEAK_COLOR : BASELINE_COLOR;
            RenderUtils.drawRect(x, y, x + barWidth, innerBottom,
                    ClickGuiTheme.withAlpha(color, observation.isPeak() ? 220 : 175));
        }
    }

    private void drawLegend(RavenFontRenderer small, CpsSimulation simulation,
                            float left, float right, float top) {
        float textY = ClickGuiTheme.textY(top, 9.0f, small);
        float baselineX = left + 12.0f;
        float baselineEnd = baselineX + small.getStringWidth("baseline");
        RenderUtils.drawRect(left + 6.0f, top + 3.0f, left + 9.0f, top + 6.0f, BASELINE_COLOR);
        small.drawString("baseline", baselineX, textY, ClickGuiTheme.TEXT_MUTED, false);

        float peakX = baselineEnd + 8.0f;
        RenderUtils.drawRect(peakX, top + 3.0f, peakX + 3.0f, top + 6.0f, PEAK_COLOR);
        small.drawString("peak", peakX + 5.0f, textY, ClickGuiTheme.TEXT_MUTED, false);

        float peakEnd = peakX + 5.0f + small.getStringWidth("peak");
        String chance = format(simulation.getPeakChancePercent()) + "% peaks";
        float chanceX = right - 4.0f - small.getStringWidth(chance);
        if (chanceX >= peakEnd + 4.0f) {
            small.drawString(chance, chanceX, textY, ClickGuiTheme.TEXT_DIM, false);
            return;
        }

        String shortChance = format(simulation.getPeakChancePercent()) + "%";
        float shortX = right - 4.0f - small.getStringWidth(shortChance);
        if (shortX >= peakEnd + 4.0f) {
            small.drawString(shortChance, shortX, textY, ClickGuiTheme.TEXT_DIM, false);
        }
    }

    private void drawPeakInfo(RavenFontRenderer small, CpsSimulation simulation,
                              float left, float right, float top, boolean narrow) {
        String info;
        if (simulation.getConfig().getPeakVariation() <= 0.0D) {
            info = "peaks off";
        }
        else {
            String values = format(simulation.getEffectiveLowerPeak())
                    + " / " + format(simulation.getEffectiveHigherPeak());
            if (simulation.getConfig().isPeakTargetsClamped()) {
                info = (narrow ? "clamped " : "clamped peaks ") + values;
            }
            else {
                info = (narrow ? "peaks " : "effective peaks ") + values;
            }
        }
        ClickGuiTheme.drawTrimmed(small, info, left + 4.0f,
                ClickGuiTheme.textY(top, 9.0f, small), ClickGuiTheme.TEXT_DIM,
                Math.max(1.0f, right - left - 8.0f));
    }

    private static double graphScale(CpsSimulation simulation) {
        double scale = Math.max(20.0D, Math.ceil(simulation.getHighestCps() / 5.0D) * 5.0D);
        return Math.min(CpsSimulationConfig.MAX_CPS, Math.max(scale, simulation.getHighestCps()));
    }

    private static float cpsToY(double cps, float top, float height, double scaleMax) {
        double fraction = scaleMax <= 0.0D ? 0.0D : cps / scaleMax;
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        return top + height - (float) fraction * height;
    }

    private static String format(double value) {
        return Utils.asWholeNum(Utils.round(value, 1));
    }

    private static boolean isNarrow(float width) {
        return width < NARROW_WIDTH;
    }

    private static float getRowHeight(float width) {
        return isNarrow(width) ? NARROW_ROW_HEIGHT : WIDE_ROW_HEIGHT;
    }

    @Override
    public float getHeightF() {
        return getRowHeight(width());
    }

    @Override
    public boolean isBaseVisible() {
        return this.setting.visible;
    }
}
