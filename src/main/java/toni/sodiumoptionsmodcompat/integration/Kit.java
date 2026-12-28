package toni.sodiumoptionsmodcompat.integration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import toni.sodiumoptionsapi.api.options.EnumOptionBuilder;
import toni.sodiumoptionsapi.api.options.ModOptionsBuilder;
import toni.sodiumoptionsapi.api.options.OptionGroupBuilder;
import toni.sodiumoptionsapi.api.options.OptionPageBuilder;
import toni.sodiumoptionsmodcompat.SodiumOptionsModCompat;

/**
 * Builds the pages of one other mod. Every option is made from an {@link Access} that is looked up while the page is
 * built: when the lookup fails (the other mod renamed or removed the setting), that option is left out and listed in
 * a notice at the end of the last page. Groups and pages that end up empty are left out too. When nothing at all
 * could be read, or the integration itself throws, {@link #fail} replaces everything with one page that says so.
 */
public final class Kit {
    /** Makes the access of one option; throwing means "this setting is not there (any more)". */
    public interface Lookup {
        Access get() throws Throwable;
    }

    private final ModOptionsBuilder options;
    private final String modId;
    private final String modName;
    private final List<OptionPageBuilder> pages = new ArrayList<>();
    private final List<String> missing = new ArrayList<>();
    private final List<Access> accesses = new ArrayList<>();
    private OptionPageBuilder page;
    private OptionGroupBuilder group;
    private int groupsInPage;
    private int optionsInGroup;
    private int optionCount;
    private Runnable save = () -> { };
    private String error;

    Kit(ModOptionsBuilder options, String modId, String modName) {
        this.options = options;
        this.modId = modId;
        this.modName = modName;
    }

    public Identifier id(String path) {
        return SodiumOptionsModCompat.id(modId, path.toLowerCase(Locale.ROOT));
    }

    /** The other mod's own translation when it (still) has the key, our English text otherwise. */
    public static Component text(String key, String fallback) {
        return toni.sodiumoptionsmodcompat.legacy.LegacyText.translatable(key, fallback);
    }

    /** "LINES_AND_TEXTURE" as "Lines and texture": for values the other mod added after this was written. */
    public static String pretty(String constant) {
        String words = constant.replace('_', ' ').trim().toLowerCase(Locale.ROOT);
        return words.isEmpty() ? constant : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    /** What runs after settings were changed and applied: writing the other mod's config file. */
    public Kit onSave(Access.Source<Object> action) {
        this.save = () -> {
            try {
                Access.unwrap(action);
            } catch (Throwable t) {
                Access.logOnce("Could not save the settings of " + modName, t);
            }
        };
        return this;
    }

    public Kit page(String id, Component name) {
        endPage();
        page = options.createOptionPage(id(id)).setName(name);
        groupsInPage = 0;
        return this;
    }

    public Kit group(String id) {
        endGroup();
        group = options.createOptionGroup(id(id));
        optionsInGroup = 0;
        return this;
    }

    private void endGroup() {
        if (group != null && optionsInGroup > 0) {
            page.addOptionGroup(group);
            groupsInPage++;
        }
        group = null;
    }

    private void endPage() {
        endGroup();
        if (page != null && groupsInPage > 0) pages.add(page);
        page = null;
    }

    private Access find(String label, Lookup lookup, Class<?>... types) {
        try {
            Access access = Access.unwrap(lookup::get);
            for (Class<?> type : types) {
                if (type == access.type || (type == Enum.class && access.type.isEnum())) {
                    accesses.add(access);
                    return access;
                }
            }
            missing.add(label + " (now a " + access.type.getSimpleName() + ")");
        } catch (Throwable t) {
            missing.add(label + " (" + Access.brief(t) + ")");
        }
        return null;
    }

    public Kit toggle(String id, Component name, Component tooltip, Lookup lookup, toni.sodiumoptionsapi.api.options.OptionFlag... flags) {
        Access access = find(id, lookup, boolean.class, Boolean.class);
        if (access == null) return this;
        group.addOption(options.createBooleanOption(id(id))
            .setName(name)
            .setTooltip(tooltip)
            .setDefaultValue((Boolean) access.defaultValue)
            .setFlags(flags)
            .setBinding(access::write, () -> (Boolean) access.read())
            .setStorageHandler(save));
        added();
        return this;
    }

    public Kit slider(String id, Component name, Component tooltip, int min, int max, int step, IntFunction<Component> format, Lookup lookup) {
        Access access = find(id, lookup, int.class, Integer.class);
        if (access == null) return this;
        group.addOption(options.createIntegerOption(id(id))
            .setName(name)
            .setTooltip(tooltip)
            .setRange(min, max, step)
            .setValueFormatter(format)
            .setDefaultValue(clamp((Integer) access.defaultValue, min, max))
            .setBinding(access::write, () -> clamp((Integer) access.read(), min, max))
            .setStorageHandler(save));
        added();
        return this;
    }

    /** {@code names}: constant name to its text; constants that are not in it show their own name. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public Kit cycle(String id, Component name, Component tooltip, Map<String, Component> names, Lookup lookup) {
        Access access = find(id, lookup, Enum.class);
        if (access == null) return this;
        EnumOptionBuilder option = options.createEnumOption(id(id), (Class) access.type);
        option.setName(name);
        option.setTooltip(tooltip);
        option.setElementNameProvider(value -> {
            String constant = ((Enum<?>) value).name();
            Component known = names.get(constant);
            return known != null ? known : Component.literal(pretty(constant));
        });
        option.setDefaultValue((Enum) access.defaultValue);
        option.setBinding(access::write, access::read);
        option.setStorageHandler(save);
        group.addOption(option);
        added();
        return this;
    }

    private void added() {
        optionsInGroup++;
        optionCount++;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private Component literalLines(String intro, List<String> lines) {
        StringBuilder text = new StringBuilder(intro);
        int shown = 0;
        for (String line : lines) {
            if (shown++ == 12) {
                text.append("\n... and ").append(lines.size() - 12).append(" more (see the log)");
                break;
            }
            text.append("\n- ").append(line);
        }
        return Component.literal(text.toString());
    }

    /** A greyed-out entry: the only kind of text every Sodium settings screen can show. */
    private OptionGroupBuilder notice(String id, Component name, Component tooltip) {
        return options.createOptionGroup(id(id))
            .addOption(options.createBooleanOption(id(id + "_notice"))
                .setName(name)
                .setTooltip(tooltip)
                .setEnabled(false)
                .setDefaultValue(false)
                .setBinding(value -> { }, () -> false));
    }

    /** Hands the pages to Sodium Options API. */
    void finish() {
        endPage();
        if (pages.isEmpty()) {
            throw new IllegalStateException(missing.isEmpty() ? "no settings were found" : "none of its settings could be read: " + String.join(", ", missing));
        }
        if (!missing.isEmpty()) {
            Access.logOnce(modName + ": " + missing.size() + " settings are not shown: " + String.join(", ", missing), new IllegalStateException("changed in an update"));
            pages.get(pages.size() - 1).addOptionGroup(notice("unavailable",
                toni.sodiumoptionsmodcompat.legacy.LegacyText.translatable("sodium_options_mod_compat.missing", "%s settings unavailable", missing.size()),
                literalLines(modName + " changed these settings in an update, so they are not shown here until Sodium Options Mod Compat"
                    + " is updated. Everything else on these pages works, and so does " + modName + "'s own settings screen.", missing)));
        }
        for (OptionPageBuilder built : pages) options.addPage(built);
    }

    /** Instead of the pages: one page that says the settings could not be shown, and why. Never throws. */
    void fail(Throwable t) {
        error = Access.brief(t);
        SodiumOptionsModCompat.LOG.error("The settings of {} can't be shown in Sodium's video settings. {} still works, and so does its own settings screen.", modName, modName, t);
        pages.clear();
        accesses.clear();
        optionCount = 0;
        OptionPageBuilder errorPage = options.createOptionPage(id("error"))
            .setName(toni.sodiumoptionsmodcompat.legacy.LegacyText.translatable("sodium_options_mod_compat.error.page", "Unavailable"))
            .addOptionGroup(notice("error",
                toni.sodiumoptionsmodcompat.legacy.LegacyText.translatable("sodium_options_mod_compat.error", "Settings unavailable"),
                Component.literal("Sodium Options Mod Compat could not read the settings of " + modName + ". " + modName
                    + " probably changed in an update. The game and " + modName + " still work, and you can use " + modName
                    + "'s own settings screen until Sodium Options Mod Compat is updated.\n\nDetails: " + error)));
        options.addPage(errorPage);
    }

    Integrations.Report report() {
        return new Integrations.Report(modId, error != null ? 1 : pages.size(), optionCount, List.copyOf(missing), error, List.copyOf(accesses), save);
    }
}
