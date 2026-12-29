package com.justconfig;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** Signatures of the real class in Just Config 0.5.0. Only for the compiler, so nothing here runs. */
public final class Page {
    public Page onOff(Supplier<Boolean> get, Consumer<Boolean> set) {
        throw new AssertionError();
    }

    public Page category(String key) {
        throw new AssertionError();
    }

    public Page badge(Supplier<Component> badge) {
        throw new AssertionError();
    }

    public Page preview(JustConfig.Content preview) {
        throw new AssertionError();
    }

    public Page toggle(String key, boolean start, Supplier<Boolean> get, Consumer<Boolean> set) {
        throw new AssertionError();
    }

    public <T> Page choice(String key, List<T> options, Function<T, Component> label, T start, Supplier<T> get,
                           Consumer<T> set) {
        throw new AssertionError();
    }

    public Page color(String key, int start, Supplier<Integer> get, Consumer<Integer> set) {
        throw new AssertionError();
    }

    public Page key(KeyMapping mapping) {
        throw new AssertionError();
    }

    public Page button(String key, Component label, Runnable press) {
        throw new AssertionError();
    }

    public Page screen(String key, Component label, UnaryOperator<Screen> open) {
        throw new AssertionError();
    }

    public Page info(String key, Supplier<Component> value) {
        throw new AssertionError();
    }

    public Page box(HudElement box) {
        throw new AssertionError();
    }

    public Page name(String id, Component name) {
        throw new AssertionError();
    }

    public Page about(Supplier<Component> about) {
        throw new AssertionError();
    }

    public Page locked(Supplier<Component> reason) {
        throw new AssertionError();
    }

    public Page gap() {
        throw new AssertionError();
    }
}
