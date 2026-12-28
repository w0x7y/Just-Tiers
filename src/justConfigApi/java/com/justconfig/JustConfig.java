package com.justconfig;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Signatures of the real class in Just Config 0.4.0. Only for the compiler, so nothing here runs. */
public final class JustConfig {
    @FunctionalInterface
    public interface Content {
        boolean draw(GuiGraphicsExtractor graphics, int x, int y, int width, int height, float opacity);
    }

    public static Page page(String mod, Runnable save) {
        throw new AssertionError();
    }

    public static HudElement box(Identifier id, Component name, double x, double y, double width, double height,
                                 Content content) {
        throw new AssertionError();
    }
}
