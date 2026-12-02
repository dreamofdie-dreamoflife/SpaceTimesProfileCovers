package dev.spacetimescovers;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class GpuCoverTexture extends DynamicTexture {
    private GpuCoverTexture(Identifier id, NativeImage image) {
        super(id::toString, image);
        sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        setPixels(null);
    }

    static void register(Identifier id, NativeImage image) {
        Minecraft.getInstance().getTextureManager().register(id, new GpuCoverTexture(id, image));
    }
}
