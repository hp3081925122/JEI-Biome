package com.jei_biome.jei;

import com.jei_biome.Jei_biome;
import com.jei_biome.config.JeiBiomeConfig;
import com.jei_biome.data.BiomeBlockIndexCache;
import com.jei_biome.data.BiomeBlockIndexCacheLoader;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IAdvancedRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import org.hp.hpslib.jei.runtime.IndexedLookupPlugin;
import org.hp.hpslib.jei.runtime.RuntimeRecipeSync;

import java.util.ArrayList;
import java.util.List;

// 注册群系方块与群系生物 JEI 分类、倒排查询索引与运行时热同步。
@JeiPlugin
public final class JeiBiomePlugin implements IModPlugin {

    private static final RuntimeRecipeSync<BiomeBlockRecipe> BLOCK_SYNC = new RuntimeRecipeSync<>(BiomeBlockRecipeCategory.RECIPE_KEY);
    private static final RuntimeRecipeSync<BiomeMobRecipe> MOB_SYNC = new RuntimeRecipeSync<>(BiomeMobRecipeCategory.RECIPE_KEY);

    private static volatile CachedRecipes cachedRecipes;
    private static volatile CachedMobRecipes cachedMobRecipes;
    private static volatile BiomeBlockIndexCache jeiRegisteredCache;
    private final ResourceLocation pluginId = ResourceLocation.fromNamespaceAndPath(Jei_biome.MODID, "plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return pluginId;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        // 生物生成关闭时不注册群系生物分类，避免 JEI 保留空分类。
        if (JeiBiomeConfig.showMobSpawns()) {
            registration.addRecipeCategories(
                    new BiomeBlockRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                    new BiomeMobRecipeCategory(registration.getJeiHelpers().getGuiHelper())
            );
        } else {
            registration.addRecipeCategories(new BiomeBlockRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        jeiRegisteredCache = BiomeBlockIndexCacheLoader.load();
        List<BiomeBlockRecipe> blockRecipes = getSharedRecipes();
        BiomeBlockRecipeCategory.RECIPE_KEY.registerRecipes(registration, blockRecipes);
        BLOCK_SYNC.markRegistered(blockRecipes);
        if (JeiBiomeConfig.showMobSpawns()) {
            List<BiomeMobRecipe> mobRecipes = getSharedMobRecipes();
            BiomeMobRecipeCategory.RECIPE_KEY.registerRecipes(registration, mobRecipes);
            MOB_SYNC.markRegistered(mobRecipes);
        } else {
            MOB_SYNC.markRegistered(List.of());
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        BLOCK_SYNC.onRuntimeAvailable(runtime);
        MOB_SYNC.onRuntimeAvailable(runtime);
        refreshRuntimeRecipes();
    }

    @Override
    public void onRuntimeUnavailable() {
        BLOCK_SYNC.onRuntimeUnavailable();
        MOB_SYNC.onRuntimeUnavailable();
        jeiRegisteredCache = null;
    }

    // 在索引缓存变化时把最新群系配方安全同步到当前 JEI 运行时。
    public static void refreshRuntimeRecipes() {
        BiomeBlockIndexCache cache = BiomeBlockIndexCacheLoader.load();
        if (BLOCK_SYNC.getRuntime().isEmpty() || cache.biomes.isEmpty() || cache == jeiRegisteredCache) {
            return;
        }
        synchronized (JeiBiomePlugin.class) {
            if (BLOCK_SYNC.getRuntime().isEmpty() || cache.biomes.isEmpty() || cache == jeiRegisteredCache) {
                return;
            }
            if (!BLOCK_SYNC.replaceRecipes(getSharedRecipes())) {
                jeiRegisteredCache = cache;
                return;
            }
            if (JeiBiomeConfig.showMobSpawns()) {
                MOB_SYNC.replaceRecipes(getSharedMobRecipes());
            } else if (MOB_SYNC.getRegisteredCount() > 0) {
                MOB_SYNC.replaceRecipes(List.of());
            }
            Jei_biome.LOGGER.debug("Refreshed JEI runtime biome recipes, biomes={}", cache.biomes.size());
            jeiRegisteredCache = cache;
        }
    }

    @Override
    public void registerAdvanced(IAdvancedRegistration registration) {
        BiomeBlockRecipeCategory.RECIPE_KEY.registerLookupPlugin(
                registration,
                new IndexedLookupPlugin<>(JeiBiomePlugin::getSharedRecipes, BiomeBlockRecipe::lookupStacks)
        );
        if (JeiBiomeConfig.showMobSpawns()) {
            BiomeMobRecipeCategory.RECIPE_KEY.registerLookupPlugin(
                    registration,
                    new IndexedLookupPlugin<>(JeiBiomePlugin::getSharedMobRecipes, BiomeMobRecipe::lookupStacks)
            );
        }
    }

    public static List<BiomeBlockRecipe> getSharedRecipes() {
        BiomeBlockIndexCache cache = BiomeBlockIndexCacheLoader.load();
        CachedRecipes snapshot = cachedRecipes;
        if (snapshot != null && snapshot.sourceCache == cache) {
            return snapshot.recipes;
        }
        synchronized (JeiBiomePlugin.class) {
            snapshot = cachedRecipes;
            if (snapshot == null || snapshot.sourceCache != cache) {
                List<BiomeBlockRecipe> recipes = new ArrayList<>();
                for (BiomeBlockIndexCache.BiomeEntry entry : cache.biomes) {
                    recipes.add(new BiomeBlockRecipe(entry));
                }
                cachedRecipes = new CachedRecipes(cache, List.copyOf(recipes));
            }
            return cachedRecipes.recipes;
        }
    }

    private record CachedRecipes(BiomeBlockIndexCache sourceCache, List<BiomeBlockRecipe> recipes) {
    }

    public static List<BiomeMobRecipe> getSharedMobRecipes() {
        if (!JeiBiomeConfig.showMobSpawns()) {
            return List.of();
        }
        BiomeBlockIndexCache cache = BiomeBlockIndexCacheLoader.load();
        CachedMobRecipes snapshot = cachedMobRecipes;
        if (snapshot != null && snapshot.sourceCache == cache) {
            return snapshot.recipes;
        }
        synchronized (JeiBiomePlugin.class) {
            snapshot = cachedMobRecipes;
            if (snapshot == null || snapshot.sourceCache != cache) {
                List<BiomeMobRecipe> recipes = new ArrayList<>();
                for (BiomeBlockIndexCache.BiomeEntry entry : cache.biomes) {
                    recipes.add(new BiomeMobRecipe(entry));
                }
                cachedMobRecipes = new CachedMobRecipes(cache, List.copyOf(recipes));
            }
            return cachedMobRecipes.recipes;
        }
    }

    private record CachedMobRecipes(BiomeBlockIndexCache sourceCache, List<BiomeMobRecipe> recipes) {
    }
}
