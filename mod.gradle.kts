// This mod's own build logic, applied to every target after its build.<toolchain>.gradle.kts. The other build files
// (build.*.gradle.kts, buildSrc/, settings.gradle.kts, stonecutter.gradle.kts) belong to the template and are replaced
// by a template sync (dev/template.json), so anything only this mod needs goes here or in the gradle.properties files.
//
// Most dependencies on other mods need no code: list maven coordinates in versions/<target>/gradle.properties as
// deps.compile_mods (compile against), deps.dev_mods (present in runClient / runServer and the playtests) and
// deps.dev_mods_client (runClient only: client-only mods such as Sodium).
//
// Loader plugins have no typed accessors in this file, so name configurations as strings; `t` knows the right ones.

val t = extra["target"] as ModTarget

repositories {
    // Sodium Options API for these versions is not published yet: its jars come from the sibling project's dist/ folder
    // (coordinates local:sodium_options_api:<version>+<target>).
    flatDir { dirs(rootProject.file("../sodium-options-api/dist")) }
}

// Dynamic FPS stops drawing frames while the window is hidden, and client playtests hide the window: the game would
// never get into the world. Dev runs start with it switched off; its pages are built, read and written all the same.
tasks.withType<JavaExec>().configureEach {
    doFirst {
        val file = workingDir.resolve("config/dynamic_fps.json")
        // Dynamic FPS only writes what differs from its defaults, so its file is replaced unless it already says so
        if (!file.exists() || !Regex("\"enabled\"\\s*:\\s*false").containsMatchIn(file.readText())) {
            file.parentFile.mkdirs()
            file.writeText("{\n  \"enabled\": false\n}\n")
        }
    }
}
