package com.w0x7y.justtiers.render.model;

import com.w0x7y.justtiers.tier.Gamemode;
import com.w0x7y.justtiers.tier.Gamemodes;
import com.w0x7y.justtiers.tier.Source;
import com.w0x7y.justtiers.tier.Tier;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The decision the world nametag makes, every player, every frame, asked through a fresh
 * {@link BadgeMemo} as the nametag asks it. It used to live inside
 * {@code NametagRenderer.decorate} reaching straight into the static hub, so none of it
 * could be asserted without launching the game; behind {@link TierView} it is ordinary
 * code with a fake in front of it.
 */
class PlayerBadgeTest {

    private static Badge badge(TierView view, UUID uuid) {
        return new BadgeMemo<Badge>(badge -> badge).get(view, uuid);
    }

    @Test
    void everySiteCombinationQueriesOnlyEnabledSitesInDisplayOrder() {
        List<Source> order = List.of(Source.PVPTIERS, Source.PVPHQ, Source.SUBTIERS, Source.NOVATIERS);
        for (int mask = 0; mask < 16; mask++) {
            var enabled = java.util.EnumSet.noneOf(Source.class);
            for (int index = 0; index < 4; index++) {
                if ((mask & (1 << index)) != 0) enabled.add(order.get(index));
            }
            FakeTierView view = new FakeTierView(new NametagSettings(true, enabled, Map.of(), true,
                    NametagStyle.DEFAULT, false));
            for (Source source : order) {
                view.answering(source, Map.of(com.w0x7y.justtiers.config.JustTiersConfig.defaultGamemode(source),
                        new Tier(2, true, false)));
            }
            Badge badge = badge(view, ACCOUNT);
            assertEquals(order.stream().filter(enabled::contains).toList(), view.asked(), "selection " + mask);
            assertEquals(enabled.isEmpty(), badge.isEmpty());
            assertEquals(enabled.size(), badge.segments().stream().filter(Segment::icon).count());
        }
    }

    @Test
    void theBestTierIsTheHighestOneTheBadgeShows() {
        FakeTierView view = new FakeTierView(new NametagSettings(true,
                Set.of(Source.PVPTIERS, Source.SUBTIERS), Map.of(), false, NametagStyle.DEFAULT, false))
                .answering(Source.PVPTIERS, Map.of("crystal", new Tier(3, true, false), "axe", new Tier(1, true, true)))
                .answering(Source.SUBTIERS, Map.of("bow", new Tier(2, false, false)))
                .answering(Source.NOVATIERS, Map.of("axe", new Tier(1, true, false)));

        // One better tier is retired and the other is from a site that is off.
        assertEquals("LT2", Badge.best(view, ACCOUNT).orElseThrow().tier().label());
        assertTrue(Badge.best(view, OFFLINE).isEmpty());
        view.settings(new NametagSettings(false, Set.of(Source.PVPTIERS), Map.of(), true, NametagStyle.DEFAULT, false));
        assertTrue(Badge.best(view, ACCOUNT).isEmpty());
    }

    /** Real accounts have version-4 UUIDs. */
    private static final UUID ACCOUNT = UUID.fromString("11111111-1111-4111-8111-111111111111");
    /** Offline-sites and NPC entities get version-3 ones, and are on no leaderboard. */
    private static final UUID OFFLINE =
            UUID.nameUUIDFromBytes("Player".getBytes(StandardCharsets.UTF_8));

    private static final Map<Source, String> SELECTED = Map.of(
            Source.PVPTIERS, "crystal",
            Source.SUBTIERS, "bow",
            Source.NOVATIERS, "spleef");

    private static NametagSettings settings(boolean enabled, Set<Source> sites) {
        return new NametagSettings(enabled, sites, SELECTED, true, NametagStyle.DEFAULT, false);
    }

    private static FakeTierView view(boolean enabled, Set<Source> sites) {
        return new FakeTierView(settings(enabled, sites))
                .answering(Source.PVPTIERS, Map.of("crystal", new Tier(2, true, false)))
                .answering(Source.SUBTIERS, Map.of("bow", new Tier(1, true, false)))
                .answering(Source.NOVATIERS, Map.of("spleef", new Tier(3, false, false)));
    }

    private static Gamemode gamemode(Source source, String slug) {
        return Gamemodes.find(source, slug).orElseThrow();
    }

    // --- who gets a badge at all ---

    @Test
    void aRankedAccountGetsItsBadge() {
        assertEquals("[" + gamemode(Source.PVPTIERS, "crystal").icon().orElseThrow() + "HT2] ",
                badge(view(true, Set.of(Source.PVPTIERS)), ACCOUNT).plainText());
    }

    @Test
    void theModBeingOffCostsNothing() {
        FakeTierView view = view(false, Set.copyOf(Source.ALL));

        assertTrue(badge(view, ACCOUNT).isEmpty());
        // Not merely blank: switched off, nothing should be asking the cache at all.
        assertEquals(List.of(), view.asked());
    }

    @Test
    void anOfflineOrNpcUuidIsNeverLookedUp() {
        FakeTierView view = view(true, Set.copyOf(Source.ALL));

        assertTrue(badge(view, OFFLINE).isEmpty());
        assertEquals(List.of(), view.asked());
    }

    @Test
    void aMissingUuidIsNotAFailure() {
        FakeTierView view = view(true, Set.copyOf(Source.ALL));

        assertTrue(badge(view, null).isEmpty());
        assertEquals(List.of(), view.asked());
    }

    @Test
    void aPlayerNoSiteHasAnsweredForWearsNothing() {
        FakeTierView silent = new FakeTierView(settings(true, Set.copyOf(Source.ALL)));

        assertTrue(badge(silent, ACCOUNT).isEmpty());
        assertEquals(Source.ALL, silent.asked());
    }

    // --- which sites get asked ---

    @Test
    void aSingleSiteModeAsksOnlyItsOwnSite() {
        FakeTierView view = view(true, Set.of(Source.SUBTIERS));
        Badge badge = badge(view, ACCOUNT);

        assertEquals(List.of(Source.SUBTIERS), view.asked());
        // Cached answers from the other two are right there and must not reach the tag.
        assertEquals("[" + gamemode(Source.SUBTIERS, "bow").icon().orElseThrow() + "HT1] ", badge.plainText());
    }

    @Test
    void allModeAsksEverySite() {
        FakeTierView view = view(true, Set.copyOf(Source.ALL));
        Badge badge = badge(view, ACCOUNT);

        assertEquals(Source.ALL, view.asked());
        assertEquals("[" + gamemode(Source.PVPTIERS, "crystal").icon().orElseThrow() + "HT2 "
                        + gamemode(Source.SUBTIERS, "bow").icon().orElseThrow() + "HT1 "
                        + gamemode(Source.NOVATIERS, "spleef").icon().orElseThrow() + "LT3] ",
                badge.plainText());
    }

    @Test
    void aSiteStillInFlightIsSimplyLeftOut() {
        FakeTierView view = new FakeTierView(settings(true, Set.copyOf(Source.ALL)))
                .answering(Source.NOVATIERS, Map.of("spleef", new Tier(1, true, false)));
        Badge badge = badge(view, ACCOUNT);

        assertEquals(Source.ALL, view.asked());
        assertEquals("[" + gamemode(Source.NOVATIERS, "spleef").icon().orElseThrow() + "HT1] ",
                badge.plainText());
    }

    // --- the settings are live ---

    @Test
    void everyBadgeIsBuiltFromTheSettingsInForceRightThen() {
        FakeTierView view = view(true, Set.copyOf(Source.ALL));
        String all = badge(view, ACCOUNT).plainText();

        view.settings(settings(true, Set.of(Source.PVPTIERS)));
        String one = badge(view, ACCOUNT).plainText();

        assertNotEquals(all, one);
        assertEquals("[" + gamemode(Source.PVPTIERS, "crystal").icon().orElseThrow() + "HT2] ", one);
    }

    @Test
    void theStyleInTheSettingsReachesTheBadge() {
        NametagStyle after = new NametagStyle(BadgePosition.AFTER, false, true);
        FakeTierView view = view(true, Set.of(Source.PVPTIERS));
        view.settings(new NametagSettings(true, Set.of(Source.PVPTIERS), SELECTED, true, after, false));

        Badge badge = badge(view, ACCOUNT);
        assertEquals(BadgePosition.AFTER, badge.position());
        assertEquals(" [HT2]", badge.plainText());
    }

    @Test
    void hidingRetiredTiersIsReadFromTheSettingsToo() {
        FakeTierView view = new FakeTierView(settings(true, Set.of(Source.PVPTIERS)))
                .answering(Source.PVPTIERS, Map.of("crystal", new Tier(1, true, true)));

        assertFalse(badge(view, ACCOUNT).isEmpty());

        view.settings(new NametagSettings(true, Set.of(Source.PVPTIERS), SELECTED, false,
                NametagStyle.DEFAULT, false));
        assertTrue(badge(view, ACCOUNT).isEmpty());
    }

    @Test
    void theSelectedGamemodeIsReadFromTheSettingsToo() {
        FakeTierView view = new FakeTierView(settings(true, Set.of(Source.PVPTIERS)))
                .answering(Source.PVPTIERS,
                        Map.of("crystal", new Tier(2, true, false), "axe", new Tier(4, true, false)));

        view.settings(settings(true, Set.of(Source.PVPTIERS)).withGamemode(Source.PVPTIERS, "axe"));
        assertEquals("[" + gamemode(Source.PVPTIERS, "axe").icon().orElseThrow() + "HT4] ",
                badge(view, ACCOUNT).plainText());
    }

    @Test
    void preferringSelectionsReachesTheBadgeThroughTheSettings() {
        Set<Source> sites = Set.of(Source.PVPTIERS, Source.SUBTIERS);
        FakeTierView view = new FakeTierView(settings(true, sites))
                .answering(Source.PVPTIERS,
                        Map.of("crystal", new Tier(4, true, false), "axe", new Tier(1, true, false)))
                .answering(Source.SUBTIERS, Map.of("bow", new Tier(3, false, false)));
        String bestTiers = badge(view, ACCOUNT).plainText();
        assertTrue(bestTiers.contains(gamemode(Source.PVPTIERS, "axe").icon().orElseThrow() + "HT1"),
                bestTiers);

        view.settings(new NametagSettings(true, sites, SELECTED, true, NametagStyle.DEFAULT, true));
        String selections = badge(view, ACCOUNT).plainText();
        assertTrue(selections.contains(gamemode(Source.PVPTIERS, "crystal").icon().orElseThrow() + "HT4"),
                selections);
        assertTrue(selections.contains(gamemode(Source.SUBTIERS, "bow").icon().orElseThrow() + "LT3"),
                selections);
    }
}
