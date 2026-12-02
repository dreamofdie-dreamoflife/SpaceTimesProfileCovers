package dev.spacetimescovers;

import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.font.TextRenderLayerSet;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

public final class CoverGlyph extends BakedGlyph {
    private final boolean hidden;

    public CoverGlyph(Identifier texture, boolean hidden) {
        super(TextRenderLayerSet.of(texture), 0, 1, 0, 1, 0, 176, -6, 84);
        this.hidden = hidden;
    }

    @Override
    public void draw(DrawnGlyph glyph, Matrix4f matrix, VertexConsumer vertices, int light) {
        if (hidden) return;
        int color = (glyph.color() & 0xff000000) | 0xffffff;
        super.draw(new DrawnGlyph(glyph.x(), glyph.y(), color, 0, this, glyph.style(),
                glyph.boldOffset(), glyph.shadowOffset()), matrix, vertices, light);
    }
}
