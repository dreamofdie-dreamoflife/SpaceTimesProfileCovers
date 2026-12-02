package dev.spacetimescovers;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

public final class CoverGlyph extends BakedSheetGlyph {
    public CoverGlyph(Identifier id, BakedGlyph original, boolean hidden) {
        super(original.info(), GlyphRenderTypes.createForColorTexture(id),
                Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView(),
                0, 1, 0, 1, 0, hidden ? 0 : 176, hidden ? 0 : -6, hidden ? 0 : 84);
    }

    @Override
    public TextRenderable.Styled createGlyph(float x, float y, int color, int shadow,
                                             Style style, float bold, float offset) {
        return super.createGlyph(x, y, (color & 0xff000000) | 0xffffff, 0, style, bold, offset);
    }
}
