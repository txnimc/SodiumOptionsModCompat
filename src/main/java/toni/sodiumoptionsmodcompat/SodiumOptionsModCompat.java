package toni.sodiumoptionsmodcompat;

import toni.sodiumoptionsmodcompat.platform.Platform;
import toni.sodiumoptionsmodcompat.playtest.PlaytestBoot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entry point. Every loader's entry class (platform/<loader>) calls {@link #init} first, on the client and on
 * a dedicated server. Keep loader-specific code out of here: ask {@link Platform#get()} for what differs.
 */
public final class SodiumOptionsModCompat {
    public static final String MOD_ID = "sodium_options_mod_compat";
    public static final String NAME = "Sodium Options Mod Compat";
    public static final Logger LOG = LoggerFactory.getLogger(NAME);

    private SodiumOptionsModCompat() {
    }

    public static net.minecraft.resources.Identifier id(String namespace, String path) {
        //? if >=1.21 {
        return net.minecraft.resources.Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new net.minecraft.resources.Identifier(namespace, path);
        *///?}
    }

    public static void init(Platform platform) {
        Platform.set(platform);
        PlaytestBoot.init();
        LOG.info("{} loaded on {}", NAME, platform.loader());
    }
}
