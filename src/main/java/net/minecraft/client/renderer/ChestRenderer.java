package net.minecraft.client.renderer;

import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.tileentity.TileEntityRendererChestHelper;
import net.minecraft.item.ItemStack;

public class ChestRenderer {
    private final Map<Block, ItemStack> cachedStacks = new IdentityHashMap<>(4);

    public void renderChestBrightness(Block block, float f) {
        GlStateManager.color(f, f, f, 1.0F);
        GlStateManager.rotate(90.0F, 0.0F, 1.0F, 0.0F);
        ItemStack stack = this.cachedStacks.get(block);
        if (stack == null) {
            stack = new ItemStack(block);
            this.cachedStacks.put(block, stack);
        }
        TileEntityRendererChestHelper.instance.renderByItem(stack);
    }
}
