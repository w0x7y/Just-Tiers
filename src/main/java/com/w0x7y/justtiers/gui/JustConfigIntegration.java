package com.w0x7y.justtiers.gui;

import com.justconfig.JustConfig;
import com.justconfig.Page;
import com.w0x7y.justtiers.JustTiers;
import com.w0x7y.justtiers.JustTiersClient;
import com.w0x7y.justtiers.config.JustTiersConfig;
import com.w0x7y.justtiers.config.Palette;
import com.w0x7y.justtiers.gui.state.ControlAvailability;
import com.w0x7y.justtiers.gui.state.ControlAvailability.Reason;
import com.w0x7y.justtiers.render.Icons;
import com.w0x7y.justtiers.render.LiveTierView;
import com.w0x7y.justtiers.render.Nametags;
import com.w0x7y.justtiers.render.model.Badge;
import com.w0x7y.justtiers.render.model.BadgePosition;
import com.w0x7y.justtiers.tier.Gamemode;
import com.w0x7y.justtiers.tier.Gamemodes;
import com.w0x7y.justtiers.tier.Source;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Lists every setting in Just Config's menu, where a change applies at once. This class is
 * only ever loaded when Just Config is installed.
 */
public final class JustConfigIntegration {

    private static final JustTiersConfig DEFAULTS = new JustTiersConfig();
    /** A menu row is too narrow for a slider with every step up to a day. */
    private static final List<Integer> INTERVALS = List.of(5, 10, 15, 30, 60, 120, 240, 480, 1440);

    /** The manual refresh, on the client thread. */
    private static String refreshState = "justtiers.menu.refresh";

    public static void register() {
        Page page = JustConfig.page(JustTiers.MOD_ID, JustTiersClient.settings()::save);
        page.category("justtiers.menu.category")
                .badge(JustConfigIntegration::ownTier)
                .onOff(() -> config().isEnabled(), on -> edit(JustTiersConfig::setEnabled, on));
        page.preview(JustConfigIntegration::paintNametag)
                .screen("justtiers.menu.lookup", Component.translatable("justtiers.menu.lookup.text"),
                        menu -> new PlayerLookupScreen(Minecraft.getInstance().getUser().getName(), menu));
        toggle(page, "justtiers.option.showRetired", JustTiersConfig::isShowRetired, JustTiersConfig::setShowRetired)
                .locked(locked(ControlAvailability::showRetired));
        toggle(page, "justtiers.option.hideOwnBadge", JustTiersConfig::isHideOwnBadge, JustTiersConfig::setHideOwnBadge)
                .locked(locked(ControlAvailability::appearance))
                .gap();
        for (Source source : Source.ALL) {
            toggle(page, "justtiers.option.site", config -> config.isSiteEnabled(source),
                    (config, on) -> config.setSiteEnabled(source, on))
                    .name(source.id(), Component.translatable("justtiers.option.site", source.displayName()))
                    .locked(locked(ControlAvailability::sites));
        }
        page.gap();
        choice(page, "justtiers.option.badgePosition", List.of(BadgePosition.values()),
                position -> Component.translatable("justtiers.badge." + position.id()),
                JustTiersConfig::getBadgePosition, JustTiersConfig::setBadgePosition)
                .locked(locked(ControlAvailability::appearance));
        toggle(page, "justtiers.option.showIcons", JustTiersConfig::isShowIcons, JustTiersConfig::setShowIcons)
                .locked(locked(ControlAvailability::appearance));
        toggle(page, "justtiers.option.showBrackets", JustTiersConfig::isShowBrackets, JustTiersConfig::setShowBrackets)
                .locked(locked(ControlAvailability::appearance));
        choice(page, "justtiers.option.palette", List.of(Palette.values()),
                palette -> Component.translatable(palette.displayKey()),
                JustTiersConfig::getPalette, JustTiersConfig::setPalette);
        for (Source source : Source.ALL) {
            page.color("justtiers.option.customColor", source.defaultColor(), () -> config().getCustomColor(source),
                            color -> edit((config, next) -> config.setCustomColor(source, next), color))
                    .name(source.id(), Component.translatable("justtiers.option.customColor", source.displayName()))
                    .locked(locked(ControlAvailability::customColors));
        }
        page.gap();
        toggle(page, "justtiers.option.preferSelected", JustTiersConfig::isPreferSelectedGamemodes,
                JustTiersConfig::setPreferSelectedGamemodes)
                .locked(locked(ControlAvailability::preferSelected));
        for (Source source : Source.ALL) {
            choice(page, "justtiers.option.gamemode", Gamemodes.of(source).stream().map(Gamemode::slug).toList(),
                    slug -> gamemode(source, slug), config -> config.selectedGamemode(source),
                    (config, slug) -> config.setSelectedGamemode(source, slug))
                    .name(source.id(), Component.translatable("justtiers.option.gamemode", source.displayName()))
                    .locked(locked(state -> state.reasonFor(source), source.displayName()));
        }
        page.gap();
        choice(page, "justtiers.option.tierCache", INTERVALS, JustConfigIntegration::interval,
                JustTiersConfig::getTierCacheMinutes, JustTiersConfig::setTierCacheMinutes);
        choice(page, "justtiers.option.novaRefresh", INTERVALS, JustConfigIntegration::interval,
                JustTiersConfig::getNovaRefreshMinutes, JustTiersConfig::setNovaRefreshMinutes);
        page.button("justtiers.option.refresh", Component.translatable("justtiers.option.refresh.text"),
                        JustConfigIntegration::refresh)
                .about(() -> Component.translatable(refreshState))
                .locked(() -> refreshState.equals("justtiers.command.refreshing")
                        ? Component.translatable(refreshState) : null)
                .info("justtiers.menu.indexed", () -> Component.literal(
                        String.valueOf(JustTiersClient.novaSource().indexedPlayerCount())))
                .gap();
        toggle(page, "justtiers.option.downloadProgress", JustTiersConfig::isShowDownloadProgress,
                JustTiersConfig::setShowDownloadProgress);
        // Starts where it has always been, in the bottom right corner and about as big.
        DownloadHud.look = JustConfig.box(DownloadHud.ID, Component.translatable("justtiers.menu.downloadBox"),
                1, 1, 0.3, 0.07, DownloadHud::paint);
        page.box(DownloadHud.look)
                .gap()
                .key(JustTiersKeybinds.openConfig());
    }

    /** The player's nametag as the settings make it, on the dark plate it has above their head. */
    private static boolean paintNametag(GuiGraphicsExtractor graphics, int x, int y, int width, int height,
                                        float opacity) {
        Component tag = config().isEnabled() ? Nametags.compose(
                config().nametagSettings().previewBadge(System.currentTimeMillis()), PreviewName.component())
                : PreviewName.component();
        Font font = Minecraft.getInstance().font;
        int left = x + (width - font.width(tag)) / 2;
        int top = y + (height - font.lineHeight) / 2;
        graphics.fill(left - 2, top - 2, left + font.width(tag) + 2, top + font.lineHeight + 1,
                Colors.fade(0x80000000, opacity));
        graphics.text(font, tag, left, top, Colors.fade(0xFFFFFFFF, opacity));
        return true;
    }

    /** The player's best tier, picked by the same rules as on their nametag, or null while there is none to show. */
    private static Component ownTier() {
        return Badge.best(LiveTierView.INSTANCE, Minecraft.getInstance().getUser().getProfileId())
                .map(best -> {
                    MutableComponent text = Component.empty();
                    if (config().isShowIcons()) Icons.of(best.gamemode()).ifPresent(icon -> text.append(icon).append(" "));
                    return text.append(best.tier().label() + " " + best.gamemode().displayName());
                }).orElse(null);
    }

    private static JustTiersConfig config() {
        return JustTiersClient.config();
    }

    /** The menu saves by itself once the player lets go of the mouse, so a dragged color is not written every frame. */
    private static <T> void edit(BiConsumer<JustTiersConfig, T> set, T value) {
        JustTiersClient.settings().edit(config -> set.accept(config, value));
    }

    private static Page toggle(Page page, String key, Function<JustTiersConfig, Boolean> get,
                               BiConsumer<JustTiersConfig, Boolean> set) {
        return page.toggle(key, get.apply(DEFAULTS), () -> get.apply(config()), on -> edit(set, on));
    }

    private static <T> Page choice(Page page, String key, List<T> options, Function<T, Component> label,
                                   Function<JustTiersConfig, T> get, BiConsumer<JustTiersConfig, T> set) {
        return page.choice(key, options, label, get.apply(DEFAULTS), () -> get.apply(config()), next -> edit(set, next));
    }

    private static Component gamemode(Source source, String slug) {
        Gamemode gamemode = Gamemodes.find(source, slug).orElseThrow();
        return Component.empty().append(Icons.of(gamemode).orElseThrow()).append(" " + gamemode.displayName());
    }

    private static Component interval(int minutes) {
        return minutes % 60 == 0 && minutes > 60
                ? Component.translatable("justtiers.menu.hours", String.valueOf(minutes / 60))
                : Component.translatable("justtiers.option.novaRefresh.value", String.valueOf(minutes));
    }

    /** The same reasons that gray a row on the mod's own screen, in words short enough for a menu row. */
    private static Supplier<Component> locked(Function<ControlAvailability, Reason> row, Object... args) {
        return () -> {
            JustTiersConfig config = config();
            String key = switch (row.apply(ControlAvailability.of(config.isEnabled(), config.enabledSources(),
                    config.isPreferSelectedGamemodes(), config.getPalette()))) {
                case AVAILABLE -> null;
                case MOD_DISABLED -> "justtiers.menu.nametagsOff";
                case MULTIPLE_SITES -> "justtiers.menu.multipleSites";
                case SITE_DISABLED -> "justtiers.menu.siteDisabled";
                case ONLY_SITE_NEEDED -> "justtiers.menu.onlySite";
                case SINGLE_SITE -> "justtiers.menu.singleSite";
                case PALETTE_NOT_CUSTOM -> "justtiers.menu.notCustom";
            };
            return key == null ? null : Component.translatable(key, args);
        };
    }

    private static void refresh() {
        refreshState = "justtiers.command.refreshing";
        JustTiersClient.refreshData().whenComplete((ignored, error) -> Minecraft.getInstance().execute(() ->
                refreshState = error == null ? "justtiers.menu.refreshed" : "justtiers.menu.refreshFailed"));
    }

    private JustConfigIntegration() {
    }
}
