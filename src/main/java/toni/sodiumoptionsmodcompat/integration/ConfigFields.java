package toni.sodiumoptionsmodcompat.integration;

import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;

/**
 * Options for a config object whose settings are plain fields (ETF, EMF). The names and tooltips are the other mod's
 * own translations ({@code prefix + key}, tooltip key = name key with ".tooltip"), with our English text as fallback.
 */
final class ConfigFields {
    private final Kit kit;
    private final String prefix;
    private final Access.Source<Object> config;
    private final Object defaults;

    ConfigFields(Kit kit, String prefix, Access.Source<Object> config) {
        this.kit = kit;
        this.prefix = prefix;
        this.config = config;
        this.defaults = defaultsOf(config);
    }

    /** A fresh config object holds the default values; without one the current values count as defaults. */
    private static Object defaultsOf(Access.Source<Object> config) {
        try {
            var constructor = config.get().getClass().getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (Throwable t) {
            return null;
        }
    }

    Component name(String key, String fallback) {
        return Kit.text(prefix + key, fallback);
    }

    Component tooltip(String key, String fallback) {
        String base = key.endsWith(".title") ? key.substring(0, key.length() - ".title".length()) : key;
        return Kit.text(prefix + base + ".tooltip", fallback);
    }

    private static String id(String field) {
        return field.toLowerCase(Locale.ROOT);
    }

    ConfigFields toggle(String field, String key, String fallback) {
        kit.toggle(id(field), name(key, fallback), tooltip(key, fallback), () -> Access.field(config, defaults, field));
        return this;
    }

    ConfigFields slider(String field, String key, String fallback, int min, int max, IntFunction<Component> format) {
        kit.slider(id(field), name(key, fallback), tooltip(key, fallback), min, max, 1, format, () -> Access.field(config, defaults, field));
        return this;
    }

    ConfigFields cycle(String field, String key, String fallback, Map<String, Component> names) {
        kit.cycle(id(field), name(key, fallback), tooltip(key, fallback), names, () -> Access.field(config, defaults, field));
        return this;
    }
}
