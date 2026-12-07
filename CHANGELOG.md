# Changelog

## 2.0.0

- Now for Minecraft 26.3, 26.1.2, 1.21.1 and 1.20.1 (Fabric and NeoForge, Forge on 1.20.1), rebuilt on the new mod template and on Sodium Options API 2.0 (required).
- A supported mod that changed in an update can no longer crash the game or the video settings. Its settings are looked up one by one when the pages are built: a setting that is gone is left out, with a greyed-out "settings unavailable" entry that lists what is missing, and a mod whose settings can't be read at all gets a single "Unavailable" page that says why. The supported mod and its own settings screen keep working either way.
- Works with the current Entity Texture Features (7.2.8), Entity Model Features (3.3.15), Dynamic FPS (3.11) and Continuity (3.0).
- Each supported mod now has its own entry in Sodium's settings list on Minecraft 1.21.1 and up, instead of extra pages under Sodium.
- A mod that brings its own pages for Sodium's settings keeps them and gets none from this mod (Continuity on 26.x).
- Dynamic FPS: every power state page now edits its own state (before, all pages edited the state that was active), and there are pages for "On Battery" and an idle timeout slider.
- Option values that a supported mod adds later show up with their own name instead of a wrong label.
- The mod id is now `sodium_options_mod_compat` (was `sodiumoptionsmodcompat`): official Sodium marks the old id as incompatible.

## 1.0.0

- Initial release
