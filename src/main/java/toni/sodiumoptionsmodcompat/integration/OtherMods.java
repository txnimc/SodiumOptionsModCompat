package toni.sodiumoptionsmodcompat.integration;

import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import toni.sodiumoptionsapi.api.options.OptionFlag;

/** Dynamic FPS (getters and setters on its config objects) and Continuity (option objects). */
final class OtherMods {
    private OtherMods() {
    }

    private static final String DFPS = "config.dynamic_fps.";
    private static final String DFPS_MOD = "dynamic_fps.impl.DynamicFPSMod";
    private static final String DFPS_CONFIG = "dynamic_fps.impl.config.DynamicFPSConfig";
    /** The pages of the 1.x releases, plus the battery state Dynamic FPS added later. A state it does not have is skipped. */
    private static final String[] POWER_STATES = {"HOVERED", "UNFOCUSED", "INVISIBLE", "UNPLUGGED", "ABANDONED"};

    private static Component dfps(String key, String fallback) {
        return Kit.text(DFPS + key, fallback);
    }

    private static Object orNull(Access.Source<Object> source) {
        try {
            return Access.unwrap(source);
        } catch (Throwable t) {
            return null;
        }
    }

    static void dynamicFps(Kit kit) throws Throwable {
        // the last Forge release for 1.16.5 (3.4) keeps its config in DynamicFPSMod and has no object with the defaults
        boolean older = isOlderDynamicFps();
        Access.Source<Object> config = older ? () -> Access.staticField(DFPS_MOD, "modConfig") : () -> Access.staticField(DFPS_CONFIG, "INSTANCE");
        if (config.get() == null) throw new IllegalStateException("Dynamic FPS has no config yet");
        Object defaults = older ? null : orNull(() -> Access.staticField(DFPS_CONFIG, "DEFAULTS"));
        // onConfigChanged applies the settings and writes the config file
        kit.onSave(() -> Access.callStatic(DFPS_MOD, "onConfigChanged"));

        kit.page("general", dfps("category.general", "General"));
        kit.group("enabled_section");
        kit.toggle("enabled", dfps("enabled", "Enabled"), dfps("enabled", "Enabled"),
            () -> Access.methods(config, defaults, "enabled", "setEnabled"));
        kit.group("misc");
        kit.toggle("uncap_menu_frame_rate", dfps("uncap_menu_frame_rate", "Uncap Menu FPS"),
            dfps("uncap_menu_frame_rate_tooltip", "Remove the 60 FPS limit in the main menu."),
            () -> Access.methods(config, defaults, "uncapMenuFrameRate", "setUncapMenuFrameRate"));
        Object idleDefaults = defaults == null ? null : orNull(() -> Access.call(defaults, "idle"));
        kit.slider("idle_time", dfps("idle_time", "Idle Timeout"),
            dfps("idle_time_tooltip", "Minutes without input until Dynamic FPS activates the Idle state while the game is focused."),
            0, 30, 1, value -> value <= 0 ? dfps("disabled", "Disabled") : toni.sodiumoptionsmodcompat.legacy.LegacyText.translatable(DFPS + "minutes", "%d Minute(s)", value),
            () -> older ? Access.methods(config, null, "idleTime", "setIdleTime")
                : Access.methods(() -> Access.call(config.get(), "idle"), idleDefaults, "timeout", "setTimeout"));

        Class<?> states = Class.forName("dynamic_fps.impl.PowerState");
        int unlimited = orNull(() -> Access.staticField("dynamic_fps.impl.Constants", "NO_FRAME_RATE_LIMIT")) instanceof Integer limit ? limit : older ? -1 : 260;
        for (String stateName : POWER_STATES) {
            Object state = null;
            for (Object constant : states.getEnumConstants()) {
                if (((Enum<?>) constant).name().equals(stateName)) state = constant;
            }
            if (state == null) continue;
            Object powerState = state;
            Object powerDefaults = older ? orNull(() -> Access.findMethod(Class.forName("dynamic_fps.impl.config.Config"), "getDefault", 1).invoke(null, powerState))
                : defaults == null ? null : orNull(() -> Access.call(defaults, "get", powerState));
            powerState(kit, config, powerDefaults, state, stateName.toLowerCase(java.util.Locale.ROOT), unlimited);
        }
    }

    private static boolean isOlderDynamicFps() throws ClassNotFoundException {
        try {
            Access.findField(Class.forName(DFPS_CONFIG), "INSTANCE");
            return false;
        } catch (NoSuchFieldException e) {
            return true;
        }
    }

    private static void powerState(Kit kit, Access.Source<Object> config, Object powerDefaults, Object state, String name, int unlimited) {
        Access.Source<Object> power = () -> Access.call(config.get(), "get", state);
        kit.page(name, dfps("category." + name, Kit.pretty(name)));

        kit.group(name + "_fps");
        // the slider's last step is "unlimited", which Dynamic FPS stores as its NO_FRAME_RATE_LIMIT
        kit.slider(name + "_frame_rate_target", dfps("frame_rate_target", "Frame Rate Target"), dfps("frame_rate_target", "Frame Rate Target"),
            0, 61, 1, value -> value > 60 ? Component.translatable("options.framerateLimit.max") : Component.translatable("options.framerate", value),
            () -> {
                Access raw = Access.methods(power, powerDefaults, "frameRateTarget", "setFrameRateTarget");
                return Access.of(raw.label, int.class,
                    () -> toSlider((Integer) raw.read()),
                    value -> raw.write((Integer) value > 60 ? unlimited : value),
                    toSlider((Integer) raw.defaultValue));
            });

        kit.group(name + "_sound");
        for (SoundSource source : SoundSource.values()) {
            String sound = source.getName();
            kit.slider(name + "_volume_" + sound, Component.translatable("soundCategory." + sound), Component.translatable("soundCategory." + sound),
                0, 100, 1, value -> Component.literal(value + "%"),
                () -> {
                    Object now = power.get();
                    var getter = findVolumeGetter(now.getClass());
                    var setter = Access.findMethod(now.getClass(), "setVolumeMultiplier", 2);
                    Object fallback = powerDefaults == null ? null : orNull(() -> Math.round((Float) getter.invoke(powerDefaults, source) * 100f));
                    return Access.of("volume " + sound, int.class,
                        () -> Math.round((Float) getter.invoke(power.get(), source) * 100f),
                        value -> setter.invoke(power.get(), source, (Integer) value / 100f),
                        fallback);
                });
        }

        kit.group(name + "_options");
        kit.cycle(name + "_graphics_state", dfps("graphics_state", "Graphics Options"),
            dfps("graphics_state_minimal_tooltip", "Minimal lowers the graphics settings while the game is in this state."),
            Map.of("DEFAULT", dfps("graphics_state_default", "Default"),
                "REDUCED", dfps("graphics_state_reduced", "Reduced"),
                "MINIMAL", dfps("graphics_state_minimal", "Minimal")),
            () -> Access.methods(power, powerDefaults, "graphicsState", "setGraphicsState"));
        kit.toggle(name + "_show_toasts", dfps("show_toasts", "Show Toasts"), dfps("show_toasts_tooltip", "Show Toasts"),
            () -> Access.methods(power, powerDefaults, "showToasts", "setShowToasts"));
        kit.toggle(name + "_run_garbage_collector", dfps("run_garbage_collector", "Invoke Garbage Collector"),
            dfps("run_garbage_collector_tooltip", "Invoke Garbage Collector"),
            () -> Access.methods(power, powerDefaults, "runGarbageCollector", "setRunGarbageCollector"));
    }

    private static int toSlider(int frameRate) {
        return frameRate < 0 || frameRate > 60 ? 61 : frameRate;
    }

    /** The stored value where Dynamic FPS has it, the effective one in older versions. */
    private static java.lang.reflect.Method findVolumeGetter(Class<?> type) throws NoSuchMethodException {
        try {
            return Access.findMethod(type, "rawVolumeMultiplier", 1);
        } catch (NoSuchMethodException e) {
            return Access.findMethod(type, "volumeMultiplier", 1);
        }
    }

    static void continuity(Kit kit) throws Throwable {
        String configClass = "me.pepperbell.continuity.client.config.ContinuityConfig";
        Object config = Access.staticField(configClass, "INSTANCE");
        if (config == null) throw new IllegalStateException("Continuity has no config yet");
        kit.onSave(() -> Access.call(config, "save"));
        kit.page("general", Kit.text("options.sodiumoptionsmodcompat.general", "General"));
        kit.group("connected_textures");
        continuityOption(kit, config, "connectedTextures", "connected_textures", "Connected Textures", false);
        continuityOption(kit, config, "emissiveTextures", "emissive_textures", "Emissive Textures", false);
        // Continuity 3.0.1 (26.x) no longer has this one: left out there without a notice
        continuityOption(kit, config, "customBlockLayers", "custom_block_layers", "Custom Block Layers", true);
    }

    private static void continuityOption(Kit kit, Object config, String field, String key, String fallback, boolean onlyOlderVersions) {
        if (onlyOlderVersions) {
            try {
                Access.findField(config.getClass(), field);
            } catch (NoSuchFieldException e) {
                return;
            }
        }
        kit.toggle(key, Kit.text("options.continuity." + key, fallback), Kit.text("options.continuity." + key + ".tooltip", fallback),
            () -> {
                Object option = Access.findField(config.getClass(), field).get(config);
                return Access.of(field, boolean.class,
                    () -> Access.call(option, "get"),
                    value -> Access.call(option, "set", value),
                    orNull(() -> Access.call(option, "getDefault")));
            }, OptionFlag.REQUIRES_ASSET_RELOAD);
    }
}
