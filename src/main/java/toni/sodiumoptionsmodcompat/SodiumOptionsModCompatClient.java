package toni.sodiumoptionsmodcompat;

import toni.sodiumoptionsmodcompat.platform.Platform;

/** Client-only setup, called by each loader's client entry after {@link SodiumOptionsModCompat#init}. Never runs on a dedicated server. */
public final class SodiumOptionsModCompatClient {
    private SodiumOptionsModCompatClient() {
    }

    public static void init() {
        toni.sodiumoptionsmodcompat.integration.Integrations.registerAll();
        playtestSetup();
        SodiumOptionsModCompat.LOG.info("{} client ready", SodiumOptionsModCompat.NAME);
    }

    /**
     * Playtest runs only (dev/playtest): lets the playtest source set add its test integrations before the pages are
     * collected. That class is never part of the release jar.
     */
    private static void playtestSetup() {
        if (System.getProperty("comparator.playtest.mod") == null) return;
        try {
            Class.forName("toni.sodiumoptionsmodcompat.playtest.CompatChecks").getMethod("setup").invoke(null);
        } catch (ClassNotFoundException ignored) {
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
