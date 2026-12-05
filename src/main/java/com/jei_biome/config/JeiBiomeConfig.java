package com.jei_biome.config;

import com.jei_biome.Jei_biome;
import com.jei_biome.data.BiomeBlockIndexPaths;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// 管理 Fabric 版 JEI Biome 功能开关、史莱姆区块过滤与外观自定义（默认使用可被资源包替换的半透明九宫格贴图）。
public final class JeiBiomeConfig {

    public static final String DEFAULT_PANEL_TEXTURE = "jei_biome:textures/gui/panel_background.png";
    public static final String DEFAULT_SCROLLBAR_TRACK_TEXTURE = "jei_biome:textures/gui/scrollbar_track.png";
    public static final String DEFAULT_SCROLLBAR_THUMB_TEXTURE = "jei_biome:textures/gui/scrollbar_thumb.png";

    private static final long RELOAD_CHECK_INTERVAL_MS = 500L;

    private static final String DEFAULT_CONTENT = """
            # JEI Biome 功能与外观配置 / JEI Biome feature & appearance configuration
            # 功能开关修改后需要重启游戏生效；外观配置修改保存后约 0.5 秒自动生效
            # Feature toggles require a restart; appearance settings apply automatically within ~0.5s
            #
            # 资源包作者可直接覆盖以下内置半透明九宫格贴图以适配深色或主题材质包：
            # Resource pack authors can override these built-in translucent nine-slice textures:
            #   assets/jei_biome/textures/gui/panel_background.png (16x16, 2px border)
            #   assets/jei_biome/textures/gui/scrollbar_track.png (14x14, 2px border)
            #   assets/jei_biome/textures/gui/scrollbar_thumb.png (12x14, 2px border)

            # 是否显示群系自身/地表候选方块 / Whether to display biome terrain/surface candidate blocks
            show_terrain_blocks=true

            # 是否显示地表地物方块 / Whether to display surface feature blocks
            show_surface_feature_blocks=true

            # 是否显示地下地物方块 / Whether to display underground feature blocks
            show_underground_feature_blocks=true

            # 是否显示矿石方块及矿物分布提示 / Whether to display ore blocks and ore distribution tooltips
            show_ore_blocks=true

            # 是否显示生物生成分类、刷怪蛋和生物掉落物 / Whether to display mob spawning, spawn eggs, and mob drops
            show_mob_spawns=true

            # 是否排除普通群系中仅在地下史莱姆区块生成的原版史莱姆（保留带 #minecraft:allows_surface_slime_spawns 标签的沼泽类群系）
            # Whether to exclude vanilla slime spawns in non-swamp biomes (slime chunks only), keeping #minecraft:allows_surface_slime_spawns biomes
            exclude_slime_chunk_spawns=true

            # 面板背景模式：texture（可替换贴图，默认半透明自适应）、transparent（完全透明）、color（自定义 ARGB 颜色）
            # Panel background mode: texture (resource-pack replaceable, translucent by default), transparent, or color
            panel_background_mode=texture

            # 面板背景贴图：填资源包路径（namespace:path）或 config/jei_biome/textures/ 下的本地 PNG 文件名
            # Panel background texture: resource location (namespace:path) or PNG filename in config/jei_biome/textures/
            panel_background_texture=jei_biome:textures/gui/panel_background.png

            # color 模式下的面板填充与边框颜色（ARGB 十六进制）
            # Panel fill and border colors in color mode (ARGB hex)
            panel_background_color=#1A000000
            panel_border_top_left_color=#4C000000
            panel_border_bottom_right_color=#44FFFFFF

            # 滚动条样式模式：auto（JEI 下优先使用 JEI 原生材质，无 JEI 时用可替换贴图）、texture（强制用贴图）、color（自定义颜色）
            # Scrollbar mode: auto (JEI native texture first, fallback to replaceable texture), texture, or color
            scrollbar_mode=auto

            # 滚动条轨道与滑块贴图
            # Scrollbar track & thumb textures
            scrollbar_track_texture=jei_biome:textures/gui/scrollbar_track.png
            scrollbar_thumb_texture=jei_biome:textures/gui/scrollbar_thumb.png

            # color 模式下的滚动条颜色（ARGB 十六进制）
            # Scrollbar colors in color mode (ARGB hex)
            scrollbar_track_color=#48000000
            scrollbar_thumb_color=#A0C0C0C0
            scrollbar_thumb_border_color=#88FFFFFF

            # 群系标题与分组小标题文字颜色（留空使用默认色；深色材质包可设例如 #FFE5E5E5 / #FFBBBBBB）
            # Biome header and section title text colors (leave empty for default; e.g. #FFE5E5E5 / #FFBBBBBB for dark packs)
            header_text_color=
            section_text_color=
            """;

    private static volatile CachedSettings cachedSettings;
    private static volatile long lastCheckMillis;

    private JeiBiomeConfig() {
    }

    public enum BackgroundMode {
        TEXTURE, TRANSPARENT, COLOR;

        public static BackgroundMode parse(@Nullable String raw, BackgroundMode fallback) {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "texture" -> TEXTURE;
                case "transparent", "none" -> TRANSPARENT;
                case "color", "solid" -> COLOR;
                default -> fallback;
            };
        }
    }

    public enum ScrollbarMode {
        AUTO, TEXTURE, COLOR;

        public static ScrollbarMode parse(@Nullable String raw, ScrollbarMode fallback) {
            if (raw == null || raw.isBlank()) {
                return fallback;
            }
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "auto", "jei" -> AUTO;
                case "texture" -> TEXTURE;
                case "color", "solid" -> COLOR;
                default -> fallback;
            };
        }
    }

    public record UiTheme(
            BackgroundMode panelBackgroundMode,
            String panelBackgroundTexture,
            int panelBackgroundColor,
            int panelBorderTopLeftColor,
            int panelBorderBottomRightColor,
            ScrollbarMode scrollbarMode,
            String scrollbarTrackTexture,
            String scrollbarThumbTexture,
            int scrollbarTrackColor,
            int scrollbarThumbColor,
            int scrollbarThumbBorderColor,
            @Nullable Integer headerTextColor,
            @Nullable Integer sectionTextColor
    ) {
        public static UiTheme defaults() {
            return new UiTheme(
                    BackgroundMode.TEXTURE,
                    DEFAULT_PANEL_TEXTURE,
                    0x1A000000,
                    0x4C000000,
                    0x44FFFFFF,
                    ScrollbarMode.AUTO,
                    DEFAULT_SCROLLBAR_TRACK_TEXTURE,
                    DEFAULT_SCROLLBAR_THUMB_TEXTURE,
                    0x48000000,
                    0xA0C0C0C0,
                    0x88FFFFFF,
                    null,
                    null
            );
        }

        public int resolveHeaderTextColor(int fallback) {
            return headerTextColor != null ? headerTextColor : fallback;
        }

        public int resolveSectionTextColor(int fallback) {
            return sectionTextColor != null ? sectionTextColor : fallback;
        }
    }

    private static Settings current() {
        long now = System.currentTimeMillis();
        CachedSettings snapshot = cachedSettings;
        if (snapshot != null && now - lastCheckMillis < RELOAD_CHECK_INTERVAL_MS) {
            return snapshot.settings;
        }
        lastCheckMillis = now;
        Path path = BiomeBlockIndexPaths.getConfigPath();
        long lastModified = 0L;
        try {
            if (Files.exists(path)) {
                lastModified = Files.getLastModifiedTime(path).toMillis();
            }
        } catch (Exception ignored) {
        }
        if (snapshot != null && snapshot.lastModified == lastModified) {
            return snapshot.settings;
        }
        synchronized (JeiBiomeConfig.class) {
            snapshot = cachedSettings;
            if (snapshot == null || snapshot.lastModified != lastModified) {
                Settings settings = load();
                long finalModified = lastModified;
                try {
                    if (Files.exists(path)) {
                        finalModified = Files.getLastModifiedTime(path).toMillis();
                    }
                } catch (Exception ignored) {
                }
                cachedSettings = new CachedSettings(settings, finalModified);
            }
            return cachedSettings.settings;
        }
    }

    // 预先加载或初始化配置文件。
    public static void ensureLoaded() {
        current();
    }

    public static boolean showTerrainBlocks() {
        return current().showTerrainBlocks;
    }

    public static boolean showSurfaceFeatureBlocks() {
        return current().showSurfaceFeatureBlocks;
    }

    public static boolean showUndergroundFeatureBlocks() {
        return current().showUndergroundFeatureBlocks;
    }

    public static boolean showOreBlocks() {
        return current().showOreBlocks;
    }

    public static boolean showMobSpawns() {
        return current().showMobSpawns;
    }

    public static boolean excludeSlimeChunkSpawns() {
        return current().excludeSlimeChunkSpawns;
    }

    public static UiTheme uiTheme() {
        return current().uiTheme;
    }

    private static Settings load() {
        Path path = BiomeBlockIndexPaths.getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, DEFAULT_CONTENT, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                return Settings.defaults();
            }
            Map<String, String> values = parseKeyValues(Files.readAllLines(path, StandardCharsets.UTF_8));
            UiTheme def = UiTheme.defaults();
            UiTheme theme = new UiTheme(
                    BackgroundMode.parse(values.get("panel_background_mode"), def.panelBackgroundMode),
                    nonBlankOrDefault(values.get("panel_background_texture"), def.panelBackgroundTexture),
                    parseColorOrDefault(values.get("panel_background_color"), def.panelBackgroundColor),
                    parseColorOrDefault(values.get("panel_border_top_left_color"), def.panelBorderTopLeftColor),
                    parseColorOrDefault(values.get("panel_border_bottom_right_color"), def.panelBorderBottomRightColor),
                    ScrollbarMode.parse(values.get("scrollbar_mode"), def.scrollbarMode),
                    nonBlankOrDefault(values.get("scrollbar_track_texture"), def.scrollbarTrackTexture),
                    nonBlankOrDefault(values.get("scrollbar_thumb_texture"), def.scrollbarThumbTexture),
                    parseColorOrDefault(values.get("scrollbar_track_color"), def.scrollbarTrackColor),
                    parseColorOrDefault(values.get("scrollbar_thumb_color"), def.scrollbarThumbColor),
                    parseColorOrDefault(values.get("scrollbar_thumb_border_color"), def.scrollbarThumbBorderColor),
                    parseColor(values.get("header_text_color")),
                    parseColor(values.get("section_text_color"))
            );
            return new Settings(
                    parseBool(values.get("show_terrain_blocks"), true),
                    parseBool(values.get("show_surface_feature_blocks"), true),
                    parseBool(values.get("show_underground_feature_blocks"), true),
                    parseBool(values.get("show_ore_blocks"), true),
                    parseBool(values.get("show_mob_spawns"), true),
                    parseBool(values.get("exclude_slime_chunk_spawns"), true),
                    theme
            );
        } catch (Exception exception) {
            Jei_biome.LOGGER.error("Failed to load JEI Biome feature configuration: {}", path, exception);
            return Settings.defaults();
        }
    }

    private static Map<String, String> parseKeyValues(List<String> lines) {
        Map<String, String> values = new HashMap<>();
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue;
            }
            int separator = trimmed.indexOf('=');
            if (separator <= 0) {
                continue;
            }
            String key = trimmed.substring(0, separator).trim();
            String value = trimmed.substring(separator + 1).trim();
            if (value.length() >= 2 && ((value.startsWith("\"") && value.endsWith("\"")) || (value.startsWith("'") && value.endsWith("'")))) {
                value = value.substring(1, value.length() - 1).trim();
            }
            values.put(key, value);
        }
        return values;
    }

    private static boolean parseBool(@Nullable String raw, boolean fallback) {
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        return fallback;
    }

    private static String nonBlankOrDefault(@Nullable String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return raw.trim();
    }

    private static int parseColorOrDefault(@Nullable String raw, int fallback) {
        Integer parsed = parseColor(raw);
        return parsed != null ? parsed : fallback;
    }

    private static @Nullable Integer parseColor(@Nullable String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        if (text.startsWith("#")) {
            text = text.substring(1);
        } else if (text.startsWith("0x") || text.startsWith("0X")) {
            text = text.substring(2);
        }
        if (text.length() == 6) {
            text = "FF" + text;
        } else if (text.length() != 8) {
            return null;
        }
        try {
            return (int) Long.parseLong(text, 16);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private record Settings(
            boolean showTerrainBlocks,
            boolean showSurfaceFeatureBlocks,
            boolean showUndergroundFeatureBlocks,
            boolean showOreBlocks,
            boolean showMobSpawns,
            boolean excludeSlimeChunkSpawns,
            UiTheme uiTheme
    ) {
        private static Settings defaults() {
            return new Settings(true, true, true, true, true, true, UiTheme.defaults());
        }
    }

    private record CachedSettings(Settings settings, long lastModified) {
    }
}
