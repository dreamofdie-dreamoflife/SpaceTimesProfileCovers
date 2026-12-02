package dev.spacetimescovers.mixin;

import dev.spacetimescovers.Catalog;
import dev.spacetimescovers.CoverGlyphs;
import dev.spacetimescovers.CoverGlyph;
import net.minecraft.client.font.BakedGlyph;
import net.minecraft.client.font.FontStorage;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.HashMap;
import java.util.Map;

@Mixin(FontStorage.class)
public abstract class ProfileFontMixin {
    @Shadow @Final private Identifier id;

    @Unique private static final Identifier PROFILE_FONT = Identifier.of("profiles", "profile");
    @Unique private final Map<Identifier, BakedGlyph> spacetimescovers$frames = new HashMap<>();

    @Unique private BakedGlyph spacetimescovers$blank;

    @Inject(method = "getBaked", at = @At("HEAD"), cancellable = true)
    private void spacetimescovers$substitute(int codepoint, CallbackInfoReturnable<BakedGlyph> cir) {
        boolean overlay = CoverGlyphs.animationLayer(codepoint);
        if (!PROFILE_FONT.equals(id) || (!CoverGlyphs.background(codepoint) && !overlay)) return;
        Catalog.Cover cover = Catalog.active();
        if (cover == null) return;
        Identifier texture = Catalog.texture(cover, Util.getMeasuringTimeMs());
        if (texture == null) return;
        if (overlay) {
            if (spacetimescovers$blank == null) spacetimescovers$blank = new CoverGlyph(texture, true);
            cir.setReturnValue(spacetimescovers$blank);
            return;
        }
        cir.setReturnValue(spacetimescovers$frames.computeIfAbsent(texture, frame -> new CoverGlyph(frame, false)));
    }
}
