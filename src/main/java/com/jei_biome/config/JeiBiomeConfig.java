package com.jei_biome.config;

import com.jei_biome.Jei_biome;
import com.jei_biome.data.BiomeBlockIndexPaths;
import org.hp.hpslib.render.HpslibUiTheme;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Collections;
import java.util.List;
import java.util.Map;

// 管理 JEI Biome 功能开关、史莱姆区块过滤及可选外观覆写（未填外观项默认继承 HPSlib 全局材质包/主题配置）。
public final class JeiBiomeConfig {

    private static final long RELOAD_CHECK_INTERVAL_MS = 500L;

    private static final String DEFAULT_CONTENT = """
            # JEI Biome 功能与外观配置 / JEI Biome feature & appearance configuration
            # 功能开关修改后需要重启游戏生效；外观配置修改保存后约 0.5 秒自动生效
            # Feature toggles require a restart; appearance overrides apply automatically within ~0.5s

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

            # --- 外观覆写（全部留空则自动继承 config/hpslib/ui.toml 与资源包材质） ---
            # --- Appearance overrides (leave empty to inherit config/hpslib/ui.toml & resource pack textures) ---

            # 面板背景模式：留空继承全局，或填 texture / transparent / color
            # Panel background mode: leave empty to inherit, or texture / transparent / color
            panel_background_mode=

            # 面板背景贴图：填资源包路径（namespace:path）或 config/jei_biome/textures/ 下的 PNG 文件名
            # Panel background texture: resource location (namespace:path) or PNG filename in config/jei_biome/textures/
            panel_background_texture=

            # color 模式下的面板填充与描边颜色（ARGB 十六进制，如 #1A000000）
            # Panel fill and border colors in color mode (ARGB hex, e.g. #1A000000)
            panel_background_color=
            panel_border_top_left_color=
            panel_border_bottom_right_color=

            # 滚动条模式：留空继承全局，或填 auto / texture / color
            # Scrollbar mode: leave empty to inherit, or auto / texture / color
            scrollbar_mode=

            # 滚动条轨道与滑块贴图（texture 模式或无 JEI 回退时使用）
            # Scrollbar track & thumb textures
            scrollbar_track_texture=
            scrollbar_thumb_texture=

            # color 模式下的滚动条颜色（ARGB 十六进制）
            # Scrollbar colors in color mode (ARGB hex)
            scrollbar_track_color=
            scrollbar_thumb_color=
            scrollbar_thumb_border_color=

            # 群系标题与分组小标题文字颜色（如深色材质包可设 #FFE5E5E5 / #FFBBBBBB）
            # Biome header and section title text colors (e.g. #FFE5E5E5 / #FFBBBBBB for dark resource packs)
            header_text_color=
            section_text_color=
            """;

    private static volatile CachedSettings cachedSettings;
    private static volatile long lastCheckMillis;

    private JeiBiomeConfig() {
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

    // 返回群系自身/地表候选方块开关状态。
    // 预先加载或初始化配置文件。
    public static void ensureLoaded() {
        current();
    }

    public static boolean showTerrainBlocks() {
        return current().showTerrainBlocks;
    }

    // 返回地表地物方块开关状态。
    public static boolean showSurfaceFeatureBlocks() {
        return current().showSurfaceFeatureBlocks;
    }

    // 返回地下地物方块开关状态。
    public static boolean showUndergroundFeatureBlocks() {
        return current().showUndergroundFeatureBlocks;
    }

    // 返回矿石方块开关状态。
    public static boolean showOreBlocks() {
        return current().showOreBlocks;
    }

    // 返回生物生成分类开关状态。
    public static boolean showMobSpawns() {
        return current().showMobSpawns;
    }

    // 返回是否排除普通群系中仅限史莱姆区块的原版史莱姆。
    public static boolean excludeSlimeChunkSpawns() {
        return current().excludeSlimeChunkSpawns;
    }

    // 返回合并后的当前外观主题（以 HPSlib 全局主题为底，叠加本模组配置文件中的非空覆写项）。
    public static HpslibUiTheme.PanelTheme uiTheme() {
        return HpslibUiTheme.merge(
                HpslibUiTheme.current(),
                current().themeOverrides,
                BiomeBlockIndexPaths.getLocalTexturesDir()
        );
    }

    // 读取配置文件；首次运行时写入带中英文注释的默认配置。
    private static Settings load() {
        Path path = BiomeBlockIndexPaths.getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, DEFAULT_CONTENT, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                return Settings.defaults();
            }
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            Map<String, String> values = HpslibUiTheme.parseKeyValueLines(lines);
            return new Settings(
                    parseBool(values.get("show_terrain_blocks"), true),
                    parseBool(values.get("show_surface_feature_blocks"), true),
                    parseBool(values.get("show_underground_feature_blocks"), true),
                    parseBool(values.get("show_ore_blocks"), true),
                    parseBool(values.get("show_mob_spawns"), true),
                    parseBool(values.get("exclude_slime_chunk_spawns"), true),
                    Collections.unmodifiableMap(values)
            );
        } catch (Exception exception) {
            Jei_biome.LOGGER.error("Failed to load JEI Biome feature configuration: {}", path, exception);
            return Settings.defaults();
        }
    }

    private static boolean parseBool(String raw, boolean fallback) {
        if ("true".equalsIgnoreCase(raw)) {
            return true;
        }
        if ("false".equalsIgnoreCase(raw)) {
            return false;
        }
        return fallback;
    }

    private record Settings(
            boolean showTerrainBlocks,
            boolean showSurfaceFeatureBlocks,
            boolean showUndergroundFeatureBlocks,
            boolean showOreBlocks,
            boolean showMobSpawns,
            boolean excludeSlimeChunkSpawns,
            Map<String, String> themeOverrides
    ) {
        private static Settings defaults() {
            return new Settings(true, true, true, true, true, true, Map.of());
        }
    }

    private record CachedSettings(Settings settings, long lastModified) {
    }
}
