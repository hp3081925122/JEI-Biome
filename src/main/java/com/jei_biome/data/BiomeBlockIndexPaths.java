package com.jei_biome.data;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

public final class BiomeBlockIndexPaths {

    private BiomeBlockIndexPaths() {
    }

    public static Path getCachePath() {
        return FMLPaths.CONFIGDIR.get().resolve("jei_biome").resolve("biome_blocks.json");
    }

    // 返回 JEI Biome 功能开关配置文件路径。
    public static Path getConfigPath() {
        return FMLPaths.CONFIGDIR.get().resolve("jei_biome").resolve("features.toml");
    }

    // 返回 JEI Biome 专属本地背景/滚轮图片目录路径。
    public static Path getLocalTexturesDir() {
        return FMLPaths.CONFIGDIR.get().resolve("jei_biome").resolve("textures");
    }
}
