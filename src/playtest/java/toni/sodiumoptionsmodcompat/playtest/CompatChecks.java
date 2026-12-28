package toni.sodiumoptionsmodcompat.playtest;

import toni.sodiumoptionsapi.api.options.SodiumOptions;
import toni.sodiumoptionsmodcompat.integration.Access;
import toni.sodiumoptionsmodcompat.integration.Integrations;

/**
 * Playtest checks (dev/playtest/client/compat.txt). Inside a playtest two more "mods" get pages, to show what a player
 * sees when a mod changed: one whose integration throws (a page that says so) and one with a setting that is gone (a
 * notice under the settings that still work).
 */
public final class CompatChecks {
    private CompatChecks() {
    }

    /** Stands in for another mod's config object. */
    public static final class FakeConfig {
        public boolean stillThere = true;
    }

    private static Object field(Object owner, String name) throws ReflectiveOperationException {
        return Access.findField(owner.getClass(), name).get(owner);
    }

    /** Opens Sodium's / Embeddium's video settings, which Sodium Options API shows as its own screen. */
    private static Object openSettings() throws ReflectiveOperationException {
        var minecraft = net.minecraft.client.Minecraft.getInstance();
        minecraft.gui.setScreen((net.minecraft.client.gui.screens.Screen) Class.forName("me.jellysquid.mods.sodium.client.gui.SodiumOptionsGUI")
            .getConstructor(net.minecraft.client.gui.screens.Screen.class).newInstance((Object) null));
        return minecraft.gui.screen();
    }

    private static ol1v3.comparator.api.Checks.Result open(String modId) {
        try {
            Object screen = openSettings();
            for (Object mod : (Iterable<?>) field(field(screen, "model"), "mods")) {
                if (!modId.equals(Access.call(mod, "id"))) continue;
                Object page = ((java.util.List<?>) Access.call(mod, "pages")).get(0);
                double top = ((java.util.Map<?, Integer>) field(screen, "pageTops")).get(page);
                top = Math.min(top, ((Number) Access.call(screen, "maxScroll")).doubleValue());
                Access.findField(screen.getClass(), "scrollTarget").setDouble(screen, top);
                Access.findField(screen.getClass(), "scroll").setDouble(screen, top);
                Access.findField(screen.getClass(), "selected").set(screen, page);
                return ol1v3.comparator.api.Checks.result(true, "opened");
            }
            return ol1v3.comparator.api.Checks.result(false, "no page of " + modId + " in Sodium's settings");
        } catch (Throwable e) {
            return ol1v3.comparator.api.Checks.result(false, e.toString());
        }
    }

    /** What the other mod has now, for every setting on its pages. */
    private static java.util.List<Object> values(Integrations.Report report) {
        java.util.List<Object> values = new java.util.ArrayList<>();
        for (Access access : report.accesses()) values.add(access.read());
        return values;
    }

    private static Integrations.Report report(String modId) {
        Integrations.Report report = Integrations.reports().get(modId);
        if (report == null) {
            // Sodium 0.5 and Embeddium only ask for the pages when the settings screen opens
            SodiumOptions.collect();
            report = Integrations.reports().get(modId);
        }
        return report;
    }

    /**
     * Forge stops at a "mods loaded with warnings" screen when a mod in the run has something to warn about, and the
     * playtest would wait there forever: close it like a player would.
     */
    private static void closeLoadingWarnings() {
        Thread closer = new Thread(() -> {
            try {
                for (int i = 0; i < 600; i++) {
                    Thread.sleep(500);
                    var minecraft = net.minecraft.client.Minecraft.getInstance();
                    if (minecraft == null || minecraft.gui == null) continue;
                    if (minecraft.level != null) return;
                    var screen = minecraft.gui.screen();
                    if (screen != null && screen.getClass().getSimpleName().contains("LoadingError")) {
                        minecraft.execute(() -> {
                            if (minecraft.gui.screen() == screen) screen.onClose();
                        });
                    }
                }
            } catch (InterruptedException ignored) {
                // the game is closing
            }
        }, "playtest-loading-warnings");
        closer.setDaemon(true);
        closer.start();
    }

    /**
     * At client init, in playtest runs only (SodiumOptionsModCompatClient calls it by name): the two test "mods", which
     * have to be there before Sodium collects the pages.
     */
    public static void setup() {
        closeLoadingWarnings();
        FakeConfig fake = new FakeConfig();
        Integrations.addForTest("minecraft", "Broken Test Mod", kit -> {
            Class.forName("example.mod.that.changed.Config");
        });
        Integrations.addForTest("sodium_options_mod_compat", "Half Broken Test Mod", kit -> {
            kit.page("test", net.minecraft.network.chat.Component.literal("Test"));
            kit.group("test");
            kit.toggle("still_there", net.minecraft.network.chat.Component.literal("Still there"), net.minecraft.network.chat.Component.literal("A setting that works."),
                () -> Access.field(() -> fake, null, "stillThere"));
            kit.toggle("renamed", net.minecraft.network.chat.Component.literal("Renamed"), net.minecraft.network.chat.Component.literal("A setting that is gone."),
                () -> Access.field(() -> fake, null, "renamedInAnUpdate"));
        });
    }

    public static void register() {
        // java compat_ok dynamic_fps  -> that mod's pages were built and every setting was found
        ol1v3.comparator.api.Checks.registerWithArgument("compat_ok", arg -> {
            Integrations.Report report = report(arg.trim());
            if (report == null) return ol1v3.comparator.api.Checks.result(false, "no pages for " + arg.trim() + " (is the mod in the run?)");
            boolean ok = report.error() == null && report.missing().isEmpty() && report.options() > 0;
            return ol1v3.comparator.api.Checks.result(ok, report.pages() + " pages, " + report.options() + " options"
                + (report.error() != null ? ", error: " + report.error() : "") + (report.missing().isEmpty() ? "" : ", missing: " + report.missing()));
        });

        // java compat_ok_if_installed continuity  -> the same, and fine when the mod is not in this run (no build for the loader)
        ol1v3.comparator.api.Checks.registerWithArgument("compat_ok_if_installed", arg -> {
            if (!toni.sodiumoptionsmodcompat.platform.Platform.get().isModLoaded(arg.trim())) return ol1v3.comparator.api.Checks.result(true, arg.trim() + " is not installed");
            if (Integrations.hasOwnPages(arg.trim())) return ol1v3.comparator.api.Checks.result(true, arg.trim() + " has its own Sodium pages");
            Integrations.Report report = report(arg.trim());
            if (report == null) return ol1v3.comparator.api.Checks.result(false, "no pages for " + arg.trim());
            int before = Access.problemCount();
            for (Access access : report.accesses()) access.write(access.read());
            report.save().run();
            boolean ok = report.error() == null && report.missing().isEmpty() && report.options() > 0 && Access.problemCount() == before;
            return ol1v3.comparator.api.Checks.result(ok, report.pages() + " pages, " + report.options() + " options written and saved"
                + (report.error() != null ? ", error: " + report.error() : "") + (report.missing().isEmpty() ? "" : ", missing: " + report.missing()));
        });

        // java compat_writes dynamic_fps  -> every setting takes its own value back and the mod's config saves, without an error
        ol1v3.comparator.api.Checks.registerWithArgument("compat_writes", arg -> {
            Integrations.Report report = report(arg.trim());
            if (report == null) return ol1v3.comparator.api.Checks.result(false, "no pages for " + arg.trim());
            int before = Access.problemCount();
            for (Access access : report.accesses()) access.write(access.read());
            report.save().run();
            int problems = Access.problemCount() - before;
            return ol1v3.comparator.api.Checks.result(problems == 0 && !report.accesses().isEmpty(), report.accesses().size() + " settings written and saved, " + problems + " problems");
        });

        // java compat_error minecraft  -> that mod got the "unavailable" page instead of a crash
        ol1v3.comparator.api.Checks.registerWithArgument("compat_error", arg -> {
            Integrations.Report report = report(arg.trim());
            return ol1v3.comparator.api.Checks.result(report != null && report.error() != null && report.pages() == 1,
                report == null ? "no pages" : "error: " + report.error());
        });

        // java compat_open minecraft  -> the settings screen on that mod's first page, for a screenshot
        ol1v3.comparator.api.Checks.registerWithArgument("compat_open", arg -> open(arg.trim()));

        // java compat_open_if_installed continuity  -> the same, and fine when the mod is not in this run
        ol1v3.comparator.api.Checks.registerWithArgument("compat_open_if_installed", arg -> {
            if (!toni.sodiumoptionsmodcompat.platform.Platform.get().isModLoaded(arg.trim())) return ol1v3.comparator.api.Checks.result(true, arg.trim() + " is not installed");
            return open(arg.trim());
        });

        // java compat_change dynamic_fps uncap_menu_frame_rate  -> ticks that box on the settings screen and applies: the
        // other mod has the new value, and only that one changed; then the same back
        ol1v3.comparator.api.Checks.registerWithArgument("compat_change", arg -> {
            String[] w = arg.trim().split("\\s+");
            if (!toni.sodiumoptionsmodcompat.platform.Platform.get().isModLoaded(w[0])) return ol1v3.comparator.api.Checks.result(true, w[0] + " is not installed");
            try {
                StringBuilder seen = new StringBuilder();
                for (int turn = 0; turn < 2; turn++) {
                    Object screen = openSettings();
                    Object option = ((java.util.Map<?, ?>) Access.staticField("toni.sodiumoptionsapi.impl.legacy.LegacyOptionsBridge", "lastOptions"))
                        .get(toni.sodiumoptionsmodcompat.SodiumOptionsModCompat.id(w[0], w[1]));
                    if (option == null) return ol1v3.comparator.api.Checks.result(false, "no option " + w[1]);
                    Integrations.Report report = report(w[0]);
                    java.util.List<Object> before = values(report);
                    Access.call(option, "setValue", !(Boolean) Access.call(option, "getValue"));
                    if (!values(report).equals(before)) return ol1v3.comparator.api.Checks.result(false, "changed before Apply");
                    Access.call(screen, "apply");
                    java.util.List<Object> after = values(report);
                    int changed = 0;
                    for (int i = 0; i < before.size(); i++) {
                        if (before.get(i).equals(after.get(i))) continue;
                        changed++;
                        seen.append(report.accesses().get(i).label).append(' ').append(before.get(i)).append(" -> ").append(after.get(i)).append("; ");
                    }
                    if (changed != 1) return ol1v3.comparator.api.Checks.result(false, changed + " settings changed: " + seen);
                }
                return ol1v3.comparator.api.Checks.result(true, seen.toString());
            } catch (Throwable e) {
                return ol1v3.comparator.api.Checks.result(false, e.toString());
            }
        });

        // java compat_missing sodium_options_mod_compat  -> one setting is gone, the rest is shown with a notice
        ol1v3.comparator.api.Checks.registerWithArgument("compat_missing", arg -> {
            Integrations.Report report = report(arg.trim());
            return ol1v3.comparator.api.Checks.result(report != null && report.error() == null && report.missing().size() == 1 && report.options() == 1,
                report == null ? "no pages" : report.options() + " options, missing: " + report.missing());
        });
    }
}
