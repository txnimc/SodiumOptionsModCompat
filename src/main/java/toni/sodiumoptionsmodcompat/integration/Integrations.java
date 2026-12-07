package toni.sodiumoptionsmodcompat.integration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import toni.sodiumoptionsapi.api.options.SodiumOptions;
import toni.sodiumoptionsmodcompat.platform.Platform;

/**
 * Which mods get pages in Sodium's video settings. Every integration reaches the other mod by reflection only and is
 * run inside a try: a mod that changed in an update costs single options or shows an "unavailable" page, and can not
 * crash the game or the settings screen.
 */
public final class Integrations {
    /** What became of one mod's pages, for the log and the playtests. */
    public record Report(String modId, int pages, int options, List<String> missing, String error, List<Access> accesses, Runnable save) {
    }

    /** Builds the pages of one mod; anything it throws becomes the "unavailable" page. */
    public interface Builder {
        void build(Kit kit) throws Throwable;
    }

    private static final Map<String, Report> REPORTS = new LinkedHashMap<>();

    private static final java.util.Set<String> OWN_PAGES = new java.util.HashSet<>();

    /** The mod is installed and registers its Sodium pages itself. */
    public static boolean hasOwnPages(String modId) {
        return OWN_PAGES.contains(modId);
    }

    private Integrations() {
    }

    public static void registerAll() {
        register("entity_texture_features", "Entity Texture Features", EntityFeatures::textures);
        register("entity_model_features", "Entity Model Features", EntityFeatures::models);
        register("dynamic_fps", "Dynamic FPS", OtherMods::dynamicFps);
        register("continuity", "Continuity", OtherMods::continuity);
    }

    /** Adds the pages of {@code modId} when that mod is installed. The builder runs later, when Sodium builds its settings. */
    public static void register(String modId, String name, Builder builder) {
        if (!Platform.get().isModLoaded(modId)) return;
        //? if >=1.21 {
        // Official Sodium stops the game when two mods register settings under one mod id, so a mod that brings its
        // own Sodium pages keeps them and gets none from here. (1.20.1 has no such API: nothing to collide with.)
        if (Platform.get().hasOwnSodiumSettings(modId)) {
            toni.sodiumoptionsmodcompat.SodiumOptionsModCompat.LOG.info("{} has its own pages in Sodium's settings: none added", name);
            OWN_PAGES.add(modId);
            return;
        }
        //?}
        add(modId, name, builder);
    }

    /** For the playtests: pages under a mod id whatever is installed. */
    public static void addForTest(String modId, String name, Builder builder) {
        add(modId, name, builder);
    }

    static void add(String modId, String name, Builder builder) {
        SodiumOptions.register(modId, options -> {
            options.setName(name);
            Kit kit = new Kit(options, modId, name);
            try {
                builder.build(kit);
                kit.finish();
            } catch (Throwable t) {
                kit.fail(t);
            }
            synchronized (REPORTS) {
                REPORTS.put(modId, kit.report());
            }
        });
    }

    /** The mods whose pages were built so far (Sodium builds them when its config is first needed). */
    public static Map<String, Report> reports() {
        synchronized (REPORTS) {
            return new LinkedHashMap<>(REPORTS);
        }
    }
}
