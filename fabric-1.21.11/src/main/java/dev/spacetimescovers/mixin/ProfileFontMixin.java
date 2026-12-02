package dev.spacetimescovers.mixin;

import dev.spacetimescovers.Catalog;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.BakedSheetGlyph;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.util.HashMap;
import java.util.Map;

@Mixin(Font.class)
abstract class ProfileFontMixin {
    @Unique private static final Identifier COVER_FONT = Identifier.fromNamespaceAndPath("profiles", "profile");
    @Unique private final Map<Identifier, BakedGlyph> spacetimescovers$frames = new HashMap<>();

    @Inject(method = "getGlyph", at = @At("RETURN"), cancellable = true)
    private void spacetimescovers$replaceCover(int codepoint, Style style, CallbackInfoReturnable<BakedGlyph> cir) {
        if ((codepoint != 'B' && codepoint != 'E') || !(style.getFont() instanceof FontDescription.Resource font)
                || !COVER_FONT.equals(font.id())) return;
        Catalog.Cover cover = Catalog.active();
        if (cover == null) return;
        Identifier frame = Catalog.texture(cover, Util.getMillis());
        if (frame == null) return;
        BakedGlyph original = cir.getReturnValue();
        cir.setReturnValue(spacetimescovers$frames.computeIfAbsent(frame, id -> {
            var texture = Minecraft.getInstance().getTextureManager().getTexture(id);
            return new BakedSheetGlyph(original.info(), GlyphRenderTypes.createForColorTexture(id),
                    texture.getTextureView(), 0, 1, 0, 1, 0, 176, -6, 84);
        }));
    }
}
