package com.w0x7y.justtiers.gui;

import com.w0x7y.justtiers.JustTiers;
import com.w0x7y.justtiers.render.SiteColors;
import com.w0x7y.justtiers.tier.Source;
import com.w0x7y.justtiers.JustTiersClient;
import com.w0x7y.justtiers.download.DownloadProgress;
import com.w0x7y.justtiers.gui.layout.ProgressBarLayout;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Draws a small progress indicator in the bottom-right corner while the NovaTiers list is
 * downloading. It is deliberately transient: it exists only so a user whose badges have not
 * appeared can tell "still downloading" from "the site is down".
 */
public final class DownloadHud implements HudElement {

    private static final int RIGHT_MARGIN = 4;
    private static final int BOTTOM_GAP = 4;

    private static final int TRACK_WIDTH = 180;
    private static final int TRACK_HEIGHT = 4;
    private static final int PADDING = 3;
    private static final int LINE_GAP = 2;

    private static final int BACKDROP = 0x90000000;
    private static final int TRACK_COLOR = 0xFF3F3F3F;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int FAILURE_COLOR = 0xFFFF5555;

    static final Identifier ID = Identifier.fromNamespaceAndPath(JustTiers.MOD_ID, "download_progress");

    /** Places the indicator. Just Config takes over when it is installed. */
    static HudElement look = (graphics, delta) -> drawInCorner(graphics);

    public static void register() {
        HudElementRegistry.addLast(ID, new DownloadHud());

        ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) ->
                ScreenEvents.afterForeground(screen).register(
                        (openScreen, graphics, mouseX, mouseY, delta) -> {
                            // The in-game HUD keeps drawing behind an open screen, so drawing
                            // here as well would blend the backdrop twice. This path exists for
                            // the title screen and main menu, where there is no HUD at all -
                            // and where the launch download actually runs.
                            if (Minecraft.getInstance().level == null) {
                                look.extractRenderState(graphics, DeltaTracker.ZERO);
                            }
                        }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        look.extractRenderState(graphics, deltaTracker);
    }

    private static void drawInCorner(GuiGraphicsExtractor graphics) {
        boolean failed = JustTiersClient.downloadProgress().snapshot().state() == DownloadProgress.State.FAILED;
        int boxWidth = TRACK_WIDTH + PADDING * 2;
        int boxHeight = contentHeight(failed) + PADDING * 2;
        // Bottom-right: vanilla chat grows upward from the opposite corner, so nothing
        // here has to be dodged.
        paint(graphics, graphics.guiWidth() - RIGHT_MARGIN - boxWidth,
                graphics.guiHeight() - BOTTOM_GAP - boxHeight, boxWidth, boxHeight, 1);
    }

    private static int contentHeight(boolean failed) {
        int line = Minecraft.getInstance().font.lineHeight;
        return failed ? line : line + LINE_GAP + TRACK_HEIGHT;
    }

    /** Fills the given area, with the content as large as it fits. Returns false when there is nothing to show. */
    static boolean paint(GuiGraphicsExtractor graphics, int x, int y, int width, int height, float opacity) {
        if (!JustTiersClient.config().isShowDownloadProgress()) {
            return false;
        }
        DownloadProgress.Snapshot snapshot = JustTiersClient.downloadProgress().snapshot();
        if (snapshot.state() == DownloadProgress.State.IDLE) {
            return false;
        }

        graphics.fill(x, y, x + width, y + height, Colors.fade(BACKDROP, opacity));
        int contentHeight = contentHeight(snapshot.state() == DownloadProgress.State.FAILED);
        float scale = Math.min((float) width / (TRACK_WIDTH + PADDING * 2),
                (float) height / (contentHeight + PADDING * 2));
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + (width - TRACK_WIDTH * scale) / 2, y + (height - contentHeight * scale) / 2);
        graphics.pose().scale(scale);
        content(graphics, snapshot, opacity);
        graphics.pose().popMatrix();
        return true;
    }

    /** The label and the bar, from the origin. */
    private static void content(GuiGraphicsExtractor graphics, DownloadProgress.Snapshot snapshot, float opacity) {
        Font font = Minecraft.getInstance().font;
        boolean failed = snapshot.state() == DownloadProgress.State.FAILED;
        graphics.text(font,
                Component.translatable(failed ? "justtiers.download.failed" : "justtiers.download.title"),
                0, 0, Colors.fade(failed ? FAILURE_COLOR : TEXT_COLOR, opacity));

        if (failed) {
            return;
        }

        int trackTop = font.lineHeight + LINE_GAP;
        int barColor = Colors.fade(Colors.opaque(SiteColors.of(Source.NOVATIERS)), opacity);
        graphics.fill(0, trackTop, TRACK_WIDTH, trackTop + TRACK_HEIGHT, Colors.fade(TRACK_COLOR, opacity));

        String readout;
        if (snapshot.determinate()) {
            double fraction = ProgressBarLayout.fraction(snapshot.bytesRead(), snapshot.total());
            int filled = (int) Math.round(TRACK_WIDTH * fraction);
            graphics.fill(0, trackTop, filled, trackTop + TRACK_HEIGHT, barColor);
            readout = ProgressBarLayout.formatPercent(fraction);
        } else {
            // No content-length from novatiers.com, so the first download of a session can
            // only show movement and a byte count.
            int segmentWidth =
                    (int) Math.round(TRACK_WIDTH * ProgressBarLayout.MARQUEE_WIDTH_FRACTION);
            int segmentLeft =
                    (int) Math.round(TRACK_WIDTH * ProgressBarLayout.marqueeStart(System.nanoTime()));
            int clampedLeft = Math.max(0, segmentLeft);
            int clampedRight = Math.min(TRACK_WIDTH, segmentLeft + segmentWidth);
            if (clampedRight > clampedLeft) {
                graphics.fill(clampedLeft, trackTop, clampedRight, trackTop + TRACK_HEIGHT, barColor);
            }
            readout = ProgressBarLayout.formatBytes(snapshot.bytesRead());
        }

        // Right-aligned on the label's line, inside the backdrop.
        graphics.text(font, readout, TRACK_WIDTH - font.width(readout), 0, Colors.fade(TEXT_COLOR, opacity));
    }

}
