package toni.sodiumoptionsmodcompat;

import toni.sodiumoptionsmodcompat.platform.Platform;
import toni.sodiumoptionsmodcompat.playtest.PlaytestChecks;

/** Client-only setup, called by each loader's client entry after {@link SodiumOptionsModCompat#init}. Never runs on a dedicated server. */
public final class SodiumOptionsModCompatClient {
    private SodiumOptionsModCompatClient() {
    }

    public static void init() {
        // Checks a playtest script can run with `java <name>` (dev/playtest/README.md). Registering is free; they only
        // run during a playtest. Add one for each feature you want checked from inside the game.
        PlaytestChecks.register("mod_loaded", () -> PlaytestChecks.result(Platform.get() != null,
            "platform " + (Platform.get() == null ? "missing" : Platform.get().loader())));
        toni.sodiumoptionsmodcompat.integration.Integrations.registerAll();
        toni.sodiumoptionsmodcompat.selftest.CompatChecks.register();
        SodiumOptionsModCompat.LOG.info("{} client ready", SodiumOptionsModCompat.NAME);
    }
}
