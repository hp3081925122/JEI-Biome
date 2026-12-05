package com.jei_biome.emi;

import com.jei_biome.config.JeiBiomeConfig;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.stack.EmiIngredient;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.hp.hpslib.emi.EmiScrollEntry;
import org.hp.hpslib.emi.EmiScrollPanelWidget;

import java.util.ArrayList;
import java.util.List;

// 复用 HPSlib 共享 EMI 滚动面板控件，按分组展示群系文本标题与物品槽位。
public final class EmiBiomeScrollWidget extends EmiScrollPanelWidget {

    public EmiBiomeScrollWidget(EmiRecipe recipe, List<EmiScrollEntry> entries, int x, int y, int width, int height) {
        super(recipe, entries, x, y, width, height, JeiBiomeConfig::uiTheme);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private final List<EmiScrollEntry> entries = new ArrayList<>();

        public int addWrappedText(Component text, int x, int y, int color) {
            int currentY = y;
            for (FormattedCharSequence line : EmiBiomeText.split(text)) {
                entries.add(EmiScrollEntry.text(x, currentY, EmiBiomeText.TEXT_WIDTH, EmiBiomeText.LINE_HEIGHT, line, color));
                currentY += EmiBiomeText.LINE_HEIGHT;
            }
            return y + EmiBiomeText.wrappedHeight(text);
        }

        public void addStack(EmiIngredient stack, int x, int y, List<Component> tooltip) {
            entries.add(EmiScrollEntry.slot(x, y, stack, tooltip));
        }

        public EmiBiomeScrollWidget build(EmiRecipe recipe, int x, int y, int width, int height) {
            return new EmiBiomeScrollWidget(recipe, entries, x, y, width, height);
        }
    }
}
