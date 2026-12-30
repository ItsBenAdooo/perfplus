package com.itsbenadooo.perfplus.compat;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.itsbenadooo.perfplus.PerfPlusClient;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Detects which Fabulously Optimized 12.x (1.21.11) performance mods are loaded
 * so PerfPlus can display their status in Mod Menu and yield overlapping modules.
 */
public final class FoStackDetector {
    private static final String STACK_RESOURCE = "/assets/perfplus/fo-stack.json";
    private static final Gson GSON = new Gson();

    private final List<Entry> entries;
    private final boolean dynamicFpsLoaded;
    private final boolean debugifyLoaded;

    private FoStackDetector(List<Entry> entries, boolean dynamicFpsLoaded, boolean debugifyLoaded) {
        this.entries = Collections.unmodifiableList(entries);
        this.dynamicFpsLoaded = dynamicFpsLoaded;
        this.debugifyLoaded = debugifyLoaded;
    }

    public static FoStackDetector empty() {
        return new FoStackDetector(List.of(), false, false);
    }

    public static FoStackDetector detect() {
        FabricLoader loader = FabricLoader.getInstance();
        List<Entry> detected = new ArrayList<>();
        boolean hasDynamicFps = loader.isModLoaded("dynamic_fps");
        boolean hasDebugify = loader.isModLoaded("debugify");

        StackCatalog catalog = readCatalog();
        if (catalog != null && catalog.mods != null) {
            for (StackMod mod : catalog.mods) {
                if (mod == null || mod.id == null || mod.id.isBlank()) {
                    continue;
                }
                boolean loaded = loader.isModLoaded(mod.id);
                if (!loaded && mod.aliases != null) {
                    for (String alias : mod.aliases) {
                        if (loader.isModLoaded(alias)) {
                            loaded = true;
                            break;
                        }
                    }
                }
                detected.add(new Entry(
                        mod.id,
                        mod.name != null ? mod.name : mod.id,
                        mod.category != null ? mod.category : "other",
                        mod.role != null ? mod.role : "",
                        mod.slug != null ? mod.slug : mod.id,
                        mod.perfplusOverlap,
                        loaded
                ));
            }
        }
        return new FoStackDetector(detected, hasDynamicFps, hasDebugify);
    }

    private static StackCatalog readCatalog() {
        try (InputStream stream = FoStackDetector.class.getResourceAsStream(STACK_RESOURCE)) {
            if (stream == null) {
                PerfPlusClient.LOGGER.warn("Missing FO stack catalog resource: {}", STACK_RESOURCE);
                return null;
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return GSON.fromJson(reader, StackCatalog.class);
            }
        } catch (IOException | JsonSyntaxException ex) {
            PerfPlusClient.LOGGER.warn("Failed to parse FO stack catalog resource.", ex);
            return null;
        }
    }

    public List<Entry> getEntries() {
        return entries;
    }

    public boolean isDynamicFpsLoaded() {
        return dynamicFpsLoaded;
    }

    public boolean isDebugifyLoaded() {
        return debugifyLoaded;
    }

    public int countLoaded() {
        int count = 0;
        for (Entry entry : entries) {
            if (entry.loaded()) {
                count++;
            }
        }
        return count;
    }

    public record Entry(
            String id,
            String name,
            String category,
            String role,
            String modrinthSlug,
            boolean perfplusOverlap,
            boolean loaded
    ) {
    }

    private static final class StackCatalog {
        List<StackMod> mods;
    }

    private static final class StackMod {
        String id;
        List<String> aliases;
        String name;
        String slug;
        String category;
        String role;
        boolean perfplusOverlap;
    }
}
