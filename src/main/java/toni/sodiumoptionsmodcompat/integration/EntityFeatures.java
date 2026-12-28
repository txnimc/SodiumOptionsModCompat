package toni.sodiumoptionsmodcompat.integration;

import java.util.Map;
import net.minecraft.network.chat.Component;

/** Entity Texture Features and Entity Model Features: both keep their settings as public fields of a config object. */
final class EntityFeatures {
    private EntityFeatures() {
    }

    private static final String ETF = "config.entity_texture_features.";
    private static final String EMF = "entity_model_features.config.";
    private static final Component OFF = Component.translatable("options.off");

    private static Map<String, Component> updateFrequency() {
        return Map.of(
            "Never", Kit.text(ETF + "update_frequency.never", "Never"),
            "Slow", Kit.text(ETF + "update_frequency.slow", "Slow"),
            "Average", Kit.text(ETF + "update_frequency.average", "Average"),
            "Fast", Kit.text(ETF + "update_frequency.fast", "Fast"),
            "Instant", Kit.text(ETF + "update_frequency.instant", "Instant"));
    }

    /** The handler is asked for its config object every time: ETF and EMF replace the object when their own screen saves. */
    private static Access.Source<Object> config(String modClass) {
        return () -> Access.call(Access.callStatic(modClass, "config"), "getConfig");
    }

    static void textures(Kit kit) throws Throwable {
        String mod = "traben.entity_texture_features.ETF";
        // the last release for 1.16.5 is ETF 4, which keeps its config object in a static field
        boolean four = !exists(mod);
        Access.Source<Object> config = four ? () -> Access.staticField("traben.entity_texture_features.ETFClientCommon", "ETFConfigData") : config(mod);
        if (config.get() == null) throw new IllegalStateException("ETF has no config yet");
        kit.onSave(four ? EntityFeatures::saveTexturesFour : () -> Access.call(Access.callStatic(mod, "config"), "saveToFile"));
        ConfigFields fields = new ConfigFields(kit, ETF, config).notEverywhere("disableVanillaDirectoryVariantTextures", "enableArmorAndTrims",
            "enableEnchantedTextures", "skinTransparencyMode", "skinTransparencyInExtraPixels", "enableFullBodyWardenTextures");

        kit.page("textures", Kit.text("options.sodiumoptionsmodcompat.etf.textures", "Textures"));
        kit.group("random_n_custom");
        fields.toggle("enableCustomTextures", "enable_custom_textures.title", "Enable OptiFine random mobs")
            .cycle("textureUpdateFrequency_V2", "texture_update_frequency.title", "Texture update frequency", updateFrequency())
            .toggle("enableCustomBlockEntities", "custom_block_entity.title", "Block entity random textures")
            .toggle("disableVanillaDirectoryVariantTextures", "disable_default_directory.title", "Disable using default directory");
        kit.group("emissive");
        fields.toggle("enableEmissiveTextures", "enable_emissive_textures.title", "Emissive entity textures")
            .toggle("enableEmissiveBlockEntities", "emissive_block_entity.title", "Block entity textures")
            .cycle("emissiveRenderMode", "emissive_mode.title", "Emissive rendering mode", Map.of(
                "DULL", Kit.text(ETF + "emissive_mode.dull", "Default"),
                "BRIGHT", Kit.text(ETF + "emissive_mode.bright", "Brighter")))
            .toggle("alwaysCheckVanillaEmissiveSuffix", "always_check_vanilla_emissive_suffix.title", "Always check for '_e' emissive")
            .toggle("enableArmorAndTrims", "armor_enable", "Emissive armor & trims")
            .toggle("enableEnchantedTextures", "enchanted_enable", "Enchanted entity textures");
        kit.group("player_skins");
        fields.toggle("skinFeaturesEnabled", "player_skin_features.title", "Player skin features")
            .cycle("skinTransparencyMode", "transparent_skins.title", "Allow skin transparency", Map.of(
                "VANILLA", Kit.text(ETF + "transparent_skins.vanilla", "OFF"),
                "ETF_SKINS_ONLY", Kit.text(ETF + "transparent_skins.etf", "ETF skins only"),
                "ALL", Kit.text(ETF + "transparent_skins.all", "All skins")))
            .toggle("skinTransparencyInExtraPixels", "transparent_skins_extra.title", "Better vanilla skin transparency");
        if (!fields.has("skinTransparencyMode")) {
            // what ETF 4 has instead of the transparency mode
            fields.toggle("skinFeaturesEnableTransparency", "skin_features_enable_transparency.title", "Player skin transparency")
                .toggle("skinFeaturesEnableFullTransparency", "skin_features_enable_full_transparency.title", "Player skin 100% transparency");
        }
        fields.toggle("enableEnemyTeamPlayersSkinFeatures", "enable_enemy_team_players_skin_features.title", "Enemy teams skin features");
        kit.group("blinking");
        fields.toggle("enableBlinking", "blinking_mob_settings.title", "Blinking mob textures")
            .slider("blinkFrequency", "blink_frequency.title", "Blinking frequency", 1, 1024, value -> Component.literal(Integer.toString(value)))
            .slider("blinkLength", "blink_length.title", "Blinking length", 1, 20, value -> Component.literal(Integer.toString(value)));

        kit.page("misc", Kit.text("options.sodiumoptionsmodcompat.etf.misc", "Misc"));
        kit.group("misc");
        fields.cycle("illegalPathSupportMode", "allow_illegal_texture_paths.title", "Allow broken texture paths", Map.of(
                "None", OFF,
                "Entity", Kit.text(ETF + "illegal_path_mode.entity", "Entities only"),
                "All", Kit.text(ETF + "illegal_path_mode.all", "Everything")))
            .toggle("enableFullBodyWardenTextures", "warden.title", "Allow warden glowing textures for full model");
        String hide = four ? ETF : "config.entity_features.";
        kit.toggle("hideconfigbutton", Kit.text(hide + "hide_button", "Hide the settings button"),
            Kit.text(hide + "hide_button.tooltip", "Hides the Entity Features button on the title screen and in the options."),
            () -> Access.field(config, null, "hideConfigButton"));
    }

    private static boolean exists(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** The file, and then the loaded textures are looked up again, as after a change on ETF 4's own screen. */
    private static Object saveTexturesFour() throws Throwable {
        Access.callStatic("traben.entity_texture_features.utils.ETFUtils2", "saveConfig");
        return Access.callStatic("traben.entity_texture_features.texture_handlers.ETFManager", "resetInstance");
    }

    static void models(Kit kit) throws Throwable {
        String mod = "traben.entity_model_features.EMF";
        Access.Source<Object> config = config(mod);
        if (config.get() == null) throw new IllegalStateException("EMF has no config yet");
        kit.onSave(() -> Access.call(Access.callStatic(mod, "config"), "saveToFile"));
        ConfigFields fields = new ConfigFields(kit, EMF, config);

        kit.page("models", Kit.text("options.sodiumoptionsmodcompat.emf.models", "Models"));
        kit.group("options_n_fixes");
        fields.cycle("attemptPhysicsModPatch_2", "physics", "Physics Mod patch", Map.of(
                "OFF", OFF,
                "VANILLA", Kit.text(EMF + "physics.1", "Vanilla"),
                "CUSTOM", Kit.text(EMF + "physics.2", "Custom")))
            .toggle("allowEBEModConfigModify", "ebe_config_modify", "Enhanced Block Entities (EBE) Mod patch");
        kit.group("player");
        fields.toggle("preventFirstPersonHandAnimating", "prevent_hand", "Prevent first person hand animations")
            .toggle("onlyClientPlayerModel", "only_client", "Only modify your player model");
        kit.group("performance");
        fields.cycle("modelUpdateFrequency", "update", "Model update rate", updateFrequency())
            .slider("animationLODDistance", "lod", "Animation LOD distance", 0, 65, value -> value % 65 != 0 ? Component.literal(Integer.toString(value)) : OFF)
            .toggle("retainDetailOnLowFps", "low_fps_lod", "Retain LOD at low fps")
            .toggle("retainDetailOnLargerMobs", "large_mob_lod", "Retain LOD for larger mobs");
        kit.group("tools");
        fields.cycle("vanillaModelHologramRenderMode_2", "vanilla_render", "Vanilla model hologram", Map.of(
                "OFF", OFF,
                "NORMAL", Kit.text(EMF + "vanilla_render.normal", "Normal"),
                "OFFSET", Kit.text(EMF + "vanilla_render.offset", "Offset")))
            .cycle("modelExportMode", "print_mode", "Model exporting", Map.of(
                "NONE", OFF,
                "LOG_ONLY", Kit.text(EMF + "print_mode.log", "Unknown models - Log only"),
                "LOG_AND_JEM", Kit.text(EMF + "print_mode.log_jem", "Unknown models - Log & .jem"),
                "ALL_LOG_ONLY", Kit.text(EMF + "print_mode.all_log", "All models - Log only"),
                "ALL_LOG_AND_JEM", Kit.text(EMF + "print_mode.all_log_jem", "All models - Log & .jem")));
        kit.group("debugging");
        fields.cycle("renderModeChoice", "render", "Debug render mode", Map.of(
                "NORMAL", Kit.text(EMF + "render.normal", "Normal"),
                "GREEN", Kit.text(EMF + "render.green", "Flash green"),
                "LINES_AND_TEXTURE", Kit.text(EMF + "render.lines_texture", "Wireframe over texture"),
                "LINES_AND_TEXTURE_FLASH", Kit.text(EMF + "render.lines_texture_flash", "Wireframe flashing over texture"),
                "LINES", Kit.text(EMF + "render.lines", "Wireframe only"),
                "NONE", Kit.text(EMF + "render.none", "Disabled")))
            .toggle("logModelCreationData", "log_models", "Log model construction info")
            .toggle("debugOnRightClick", "debug_right_click", "Show EMF debug data on entity right click");
    }
}
