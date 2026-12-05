package com.jei_biome.client;

import com.jei_biome.Jei_biome;
import com.jei_biome.config.JeiBiomeConfig;
import com.jei_biome.data.BiomeBlockIndexPaths;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Fabric 版界面绘制工具：默认使用可被资源包替换的半透明九宫格贴图，并支持透明、本地 PNG 与自定义 ARGB 颜色。
public final class JeiBiomeUiRenderer {
    @SuppressWarnings("removal")
    private static final ResourceLocation BUILTIN_PANEL_TEXTURE =
            new ResourceLocation(Jei_biome.MODID, "textures/gui/panel_background.png");
    @SuppressWarnings("removal")
    private static final ResourceLocation BUILTIN_TRACK_TEXTURE =
            new ResourceLocation(Jei_biome.MODID, "textures/gui/scrollbar_track.png");
    @SuppressWarnings("removal")
    private static final ResourceLocation BUILTIN_THUMB_TEXTURE =
            new ResourceLocation(Jei_biome.MODID, "textures/gui/scrollbar_thumb.png");

    private static volatile ResourceManager lastResourceManager;
    private static final Map<ResourceLocation, Boolean> RESOURCE_EXISTS_CACHE = new ConcurrentHashMap<>();
    private static final Map<String, LocalTextureEntry> LOCAL_TEXTURE_CACHE = new ConcurrentHashMap<>();

    private JeiBiomeUiRenderer() {
    }

    public static void drawPanel(GuiGraphics guiGraphics, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) {
            return;
        }
        JeiBiomeConfig.UiTheme theme = JeiBiomeConfig.uiTheme();
        switch (theme.panelBackgroundMode()) {
            case TRANSPARENT -> {
            }
            case COLOR -> drawColoredPanel(guiGraphics, x, y, width, height, theme.panelBackgroundColor(), theme.panelBorderTopLeftColor(), theme.panelBorderBottomRightColor());
            case TEXTURE -> {
                if (!drawConfiguredTexture(guiGraphics, theme.panelBackgroundTexture(), x, y, width, height, 16, 16, 2, BUILTIN_PANEL_TEXTURE)) {
                    drawColoredPanel(guiGraphics, x, y, width, height, theme.panelBackgroundColor(), theme.panelBorderTopLeftColor(), theme.panelBorderBottomRightColor());
                }
            }
        }
    }

    public static void drawScrollbarTrack(GuiGraphics guiGraphics, int x, int y, int width, int height, @Nullable Runnable jeiNativeDraw) {
        if (width <= 0 || height <= 0) {
            return;
        }
        JeiBiomeConfig.UiTheme theme = JeiBiomeConfig.uiTheme();
        if (theme.scrollbarMode() == JeiBiomeConfig.ScrollbarMode.COLOR) {
            if ((theme.scrollbarTrackColor() >>> 24) != 0) {
                drawColoredPanel(guiGraphics, x, y, width, height, theme.scrollbarTrackColor(), 0x55000000, 0x38FFFFFF);
            }
            return;
        }
        if (theme.scrollbarMode() == JeiBiomeConfig.ScrollbarMode.AUTO && jeiNativeDraw != null) {
            try {
                jeiNativeDraw.run();
                return;
            } catch (LinkageError | RuntimeException ignored) {
            }
        }
        if (!drawConfiguredTexture(guiGraphics, theme.scrollbarTrackTexture(), x, y, width, height, 14, 14, 2, BUILTIN_TRACK_TEXTURE)
                && (theme.scrollbarTrackColor() >>> 24) != 0) {
            drawColoredPanel(guiGraphics, x, y, width, height, theme.scrollbarTrackColor(), 0x55000000, 0x38FFFFFF);
        }
    }

    public static void drawScrollbarThumb(GuiGraphics guiGraphics, int x, int y, int width, int height, @Nullable Runnable jeiNativeDraw) {
        if (width <= 0 || height <= 0) {
            return;
        }
        JeiBiomeConfig.UiTheme theme = JeiBiomeConfig.uiTheme();
        if (theme.scrollbarMode() == JeiBiomeConfig.ScrollbarMode.COLOR) {
            if ((theme.scrollbarThumbColor() >>> 24) != 0 || (theme.scrollbarThumbBorderColor() >>> 24) != 0) {
                drawColoredPanel(guiGraphics, x, y, width, height, theme.scrollbarThumbColor(), theme.scrollbarThumbBorderColor(), 0x60000000);
            }
            return;
        }
        if (theme.scrollbarMode() == JeiBiomeConfig.ScrollbarMode.AUTO && jeiNativeDraw != null) {
            try {
                jeiNativeDraw.run();
                return;
            } catch (LinkageError | RuntimeException ignored) {
            }
        }
        if (!drawConfiguredTexture(guiGraphics, theme.scrollbarThumbTexture(), x, y, width, height, 12, 14, 2, BUILTIN_THUMB_TEXTURE)
                && ((theme.scrollbarThumbColor() >>> 24) != 0 || (theme.scrollbarThumbBorderColor() >>> 24) != 0)) {
            drawColoredPanel(guiGraphics, x, y, width, height, theme.scrollbarThumbColor(), theme.scrollbarThumbBorderColor(), 0x60000000);
        }
    }

    private static boolean drawConfiguredTexture(
            GuiGraphics guiGraphics,
            @Nullable String rawTexture,
            int x,
            int y,
            int width,
            int height,
            int texWidth,
            int texHeight,
            int border,
            ResourceLocation fallbackBuiltin
    ) {
        String spec = rawTexture == null ? "" : rawTexture.trim();
        if (!spec.isEmpty() && spec.indexOf(':') < 0) {
            ResourceLocation localId = resolveLocalTexture(spec);
            if (localId != null) {
                RenderSystem.enableBlend();
                guiGraphics.blit(localId, x, y, width, height, 0.0F, 0.0F, 1, 1, 1, 1);
                return true;
            }
        } else if (!spec.isEmpty()) {
            ResourceLocation parsed = ResourceLocation.tryParse(spec);
            if (parsed != null && hasPackResource(parsed)) {
                drawNineSlice(guiGraphics, parsed, x, y, width, height, texWidth, texHeight, border);
                return true;
            }
        }
        if (hasPackResource(fallbackBuiltin)) {
            drawNineSlice(guiGraphics, fallbackBuiltin, x, y, width, height, texWidth, texHeight, border);
            return true;
        }
        return false;
    }

    private static void drawNineSlice(GuiGraphics guiGraphics, ResourceLocation texture, int x, int y, int width, int height, int texWidth, int texHeight, int border) {
        int b = Math.max(0, Math.min(border, Math.min(Math.min(width, height) / 2, Math.min(texWidth, texHeight) / 2)));
        RenderSystem.enableBlend();
        if (b == 0) {
            guiGraphics.blit(texture, x, y, width, height, 0.0F, 0.0F, texWidth, texHeight, texWidth, texHeight);
            return;
        }
        int centerW = width - b * 2;
        int centerH = height - b * 2;
        int srcCenterW = texWidth - b * 2;
        int srcCenterH = texHeight - b * 2;
        guiGraphics.blit(texture, x, y, b, b, 0.0F, 0.0F, b, b, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - b, y, b, b, texWidth - b, 0.0F, b, b, texWidth, texHeight);
        guiGraphics.blit(texture, x, y + height - b, b, b, 0.0F, texHeight - b, b, b, texWidth, texHeight);
        guiGraphics.blit(texture, x + width - b, y + height - b, b, b, texWidth - b, texHeight - b, b, b, texWidth, texHeight);
        if (centerW > 0 && srcCenterW > 0) {
            guiGraphics.blit(texture, x + b, y, centerW, b, b, 0.0F, srcCenterW, b, texWidth, texHeight);
            guiGraphics.blit(texture, x + b, y + height - b, centerW, b, b, texHeight - b, srcCenterW, b, texWidth, texHeight);
        }
        if (centerH > 0 && srcCenterH > 0) {
            guiGraphics.blit(texture, x, y + b, b, centerH, 0.0F, b, b, srcCenterH, texWidth, texHeight);
            guiGraphics.blit(texture, x + width - b, y + b, b, centerH, texWidth - b, b, b, srcCenterH, texWidth, texHeight);
        }
        if (centerW > 0 && centerH > 0 && srcCenterW > 0 && srcCenterH > 0) {
            guiGraphics.blit(texture, x + b, y + b, centerW, centerH, b, b, srcCenterW, srcCenterH, texWidth, texHeight);
        }
    }

    private static void drawColoredPanel(GuiGraphics guiGraphics, int x, int y, int width, int height, int fillColor, int topLeft, int bottomRight) {
        if ((fillColor >>> 24) != 0) {
            guiGraphics.fill(x, y, x + width, y + height, fillColor);
        }
        if ((topLeft >>> 24) != 0) {
            guiGraphics.fill(x, y, x + width, y + 1, topLeft);
            guiGraphics.fill(x, y, x + 1, y + height, topLeft);
        }
        if ((bottomRight >>> 24) != 0) {
            guiGraphics.fill(x + width - 1, y, x + width, y + height, bottomRight);
            guiGraphics.fill(x, y + height - 1, x + width, y + height, bottomRight);
        }
    }

    private static boolean hasPackResource(ResourceLocation location) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null) {
            return false;
        }
        ResourceManager manager = minecraft.getResourceManager();
        if (manager == null) {
            return false;
        }
        if (manager != lastResourceManager) {
            RESOURCE_EXISTS_CACHE.clear();
            lastResourceManager = manager;
        }
        return RESOURCE_EXISTS_CACHE.computeIfAbsent(location, key -> manager.getResource(key).isPresent());
    }

    @SuppressWarnings("removal")
    private static @Nullable ResourceLocation resolveLocalTexture(String relativePath) {
        try {
            Path root = BiomeBlockIndexPaths.getLocalTexturesDir().toAbsolutePath().normalize();
            Path file = root.resolve(relativePath).normalize();
            if (!file.startsWith(root) || !Files.isRegularFile(file)) {
                return null;
            }
            String cacheKey = file.toString();
            long modified = Files.getLastModifiedTime(file).toMillis();
            LocalTextureEntry cached = LOCAL_TEXTURE_CACHE.get(cacheKey);
            if (cached != null && cached.lastModified == modified) {
                return cached.valid ? cached.textureId : null;
            }
            String sanitized = relativePath.replace('\\', '/').toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
            while (sanitized.startsWith("/")) {
                sanitized = sanitized.substring(1);
            }
            if (sanitized.isEmpty()) {
                return null;
            }
            ResourceLocation textureId = new ResourceLocation(Jei_biome.MODID, "local_ui/" + Integer.toHexString(cacheKey.hashCode()) + "_" + sanitized);
            try (InputStream stream = Files.newInputStream(file)) {
                NativeImage image = NativeImage.read(stream);
                Minecraft.getInstance().getTextureManager().register(textureId, new DynamicTexture(image));
                LOCAL_TEXTURE_CACHE.put(cacheKey, new LocalTextureEntry(textureId, modified, true));
                return textureId;
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private record LocalTextureEntry(ResourceLocation textureId, long lastModified, boolean valid) {
    }
}
