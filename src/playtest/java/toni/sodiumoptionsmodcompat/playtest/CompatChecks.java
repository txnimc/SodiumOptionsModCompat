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
     * NeoForge stops at a "mods loaded with warnings" screen when a mod in the run has a deprecated metadata entry
     * (ETF, EMF and Dynamic FPS do), and the playtest would wait there forever: close it like a player would.
     */
    private static void closeLoadingWarnings() {
        Thread closer = new Thread(() -> {
            try {
                int onTitle = 0;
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
                    // after that screen NeoForge goes to the title screen without the quick-play world: open it
                    //? if >=1.21 {
                    onTitle = screen instanceof net.minecraft.client.gui.screens.TitleScreen ? onTitle + 1 : 0;
                    if (onTitle == 10) {
                        toni.sodiumoptionsmodcompat.SodiumOptionsModCompat.LOG.info("[playtest] still on the title screen: opening the playtest world");
                        minecraft.execute(() -> minecraft.createWorldOpenFlows().openWorld("playtest", () -> { }));
                    }
                    //?}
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

        // java compat_open minecraft  -> Sodium's settings screen on that mod's first page, for a screenshot (Sodium 0.6+)
        ol1v3.comparator.api.Checks.registerWithArgument("compat_open", arg -> {
            try {
                Class<?> manager = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager");
                Object config = manager.getField("CONFIG").get(null);
                config.getClass().getMethod("resetAllOptionsFromBindings").invoke(config);
                Class<?> optionPage = Class.forName("net.caffeinemc.mods.sodium.client.config.structure.OptionPage");
                for (Object mod : (Iterable<?>) config.getClass().getMethod("getModOptions").invoke(config)) {
                    if (!arg.trim().equals(mod.getClass().getMethod("configId").invoke(mod))) continue;
                    for (Object page : (Iterable<?>) mod.getClass().getMethod("pages").invoke(mod)) {
                        if (!optionPage.isInstance(page)) continue;
                        Class<?> screens = Class.forName("net.caffeinemc.mods.sodium.client.gui.VideoSettingsScreen");
                        for (var method : screens.getMethods()) {
                            if (!method.getName().equals("createScreen") || method.getParameterCount() != 2) continue;
                            var minecraft = net.minecraft.client.Minecraft.getInstance();
                            minecraft.gui.setScreen((net.minecraft.client.gui.screens.Screen) method.invoke(null, null, page));
                            return ol1v3.comparator.api.Checks.result(true, "opened");
                        }
                    }
                }
                return ol1v3.comparator.api.Checks.result(false, "no page of " + arg.trim() + " in Sodium's settings");
            } catch (ReflectiveOperationException | LinkageError e) {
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
