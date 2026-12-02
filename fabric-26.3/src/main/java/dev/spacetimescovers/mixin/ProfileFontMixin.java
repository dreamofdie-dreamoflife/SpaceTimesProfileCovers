package dev.spacetimescovers.mixin;

import dev.spacetimescovers.Catalog;
import dev.spacetimescovers.CoverGlyphs;
import dev.spacetimescovers.CoverGlyph;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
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

    @Unique private final Map<BakedGlyph, BakedGlyph> spacetimescovers$blank = new HashMap<>();

    @Inject(method = "getGlyph", at = @At("RETURN"), cancellable = true)
    private void spacetimescovers$replaceCover(int codepoint, Style style, CallbackInfoReturnable<BakedGlyph> cir) {
        boolean overlay = CoverGlyphs.animationLayer(codepoint);
        if ((!CoverGlyphs.background(codepoint) && !overlay)
                || !(style.getFont() instanceof FontDescription.Resource font)
                || !COVER_FONT.equals(font.id())) return;
        Catalog.Cover cover = Catalog.active();
        if (cover == null) return;
        Identifier frame = Catalog.texture(cover, Util.getMillis());
        if (frame == null) return;
        BakedGlyph original = cir.getReturnValue();
        if (overlay) {
            cir.setReturnValue(spacetimescovers$blank.computeIfAbsent(original, glyph -> new CoverGlyph(frame, glyph, true)));
            return;
        }
        cir.setReturnValue(spacetimescovers$frames.computeIfAbsent(frame, id -> new CoverGlyph(id, original, false)));
    }
}
