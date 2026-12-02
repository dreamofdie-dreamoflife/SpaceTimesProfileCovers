package dev.spacetimescovers;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.HashMap;
import java.util.Map;

final class CoversScreen extends Screen {
    private static final int WIDTH = 460;
    private static final int HEIGHT = 250;
    private static final int SIDEBAR = 112;
    private static final int PANEL = 120;
    private static final int GRID = 132;
    private static final int GRID_TOP = 46;
    private static final int GRID_BOTTOM = 236;
    private static final int COLUMNS = 3;
    private static final int CARD_WIDTH = 100;
    private static final int CARD_HEIGHT = 68;
    private static final int GAP = 8;
    private static final int BLACK = 0xff000000;
    private static final int WHITE = 0xffffffff;
    private static final int MUTED = 0xb3ffffff;

    private final Map<String, Float> hovers = new HashMap<>();
    private long lastFrame = Util.getMillis();
    private float dt;
    private float open;
    private float alpha;
    private float scroll;
    private float targetScroll;
    private float left;
    private float top;
    private float scale = 1;
    private boolean closing;

    CoversScreen() {
        super(Component.literal("Обложки профиля"));
        if (Catalog.failed) Catalog.retry();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
        long now = Util.getMillis();
        dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        open = unit(open + dt * (closing ? -6.5f : 4.2f));
        if (closing && open == 0) {
            super.onClose();
            return;
        }
        alpha = 1 - (float) Math.pow(1 - open, 3);
        float zoom = 0.82f + 0.18f * alpha + (float) Math.sin(Math.PI * alpha) * 0.035f;
        scale = Math.min(1f, Math.min((width - 24f) / WIDTH, (height - 18f) / HEIGHT)) * zoom;
        left = (width - WIDTH * scale) * 0.5f;
        top = (height - HEIGHT * scale) * 0.5f;
        double mx = (mouseX - left) / scale;
        double my = (mouseY - top) / scale;
        ctx.fill(0, 0, width, height, faded(BLACK));
        ctx.pose().pushMatrix();
        ctx.pose().translate(left, top);
        ctx.pose().scale(scale);
        panel(ctx, 0, SIDEBAR);
        panel(ctx, PANEL, WIDTH - PANEL);
        drawSidebar(ctx, mx, my);
        drawGallery(ctx, now, mx, my);
        ctx.pose().popMatrix();
    }

    private void panel(GuiGraphicsExtractor ctx, int x, int w) {
        rounded(ctx, x + 1, 4, w, HEIGHT, 14, faded(0x77000000));
        rounded(ctx, x, 0, w, HEIGHT, 14, faded(white(70)));
        rounded(ctx, x + 1, 1, w - 2, HEIGHT - 2, 13, faded(BLACK));
    }

    private void drawSidebar(GuiGraphicsExtractor ctx, double mx, double my) {
        rounded(ctx, 13, 15, 8, 8, 4, faded(WHITE));
        label(ctx, "SpaceTimes", 27, 14, WHITE);
        label(ctx, Catalog.covers.size() + " обложек", 27, 27, MUTED);
        rounded(ctx, 8, 48, 96, 23, 7, faded(white(38)));
        rounded(ctx, 3, 53, 2, 13, 1, faded(WHITE));
        photoIcon(ctx, 15, 53);
        label(ctx, "Обложки", 34, 54, WHITE);
        button(ctx, "Стандартная", 8, 218, 96, 23, mx, my, ProfileCovers.selected.isEmpty());
    }

    private void photoIcon(GuiGraphicsExtractor ctx, int x, int y) {
        int ink = faded(WHITE);
        rounded(ctx, x, y, 14, 12, 3, ink);
        rounded(ctx, x + 1, y + 1, 12, 10, 2, faded(BLACK));
        rounded(ctx, x + 9, y + 3, 2, 2, 1, ink);
        photoStroke(ctx, x + 3, y + 9, -52, 5, ink);
        photoStroke(ctx, x + 6, y + 5, 49, 6, ink);
    }

    private static void photoStroke(GuiGraphicsExtractor ctx, int x, int y, int angle, int length, int color) {
        ctx.pose().pushMatrix();
        ctx.pose().translate(x, y);
        ctx.pose().rotate((float) Math.toRadians(angle));
        rounded(ctx, 0, 0, length, 1, 0, color);
        ctx.pose().popMatrix();
    }

    private void drawGallery(GuiGraphicsExtractor ctx, long now, double mx, double my) {
        label(ctx, "Обложки профиля", GRID, 13, WHITE);
        rounded(ctx, GRID, 32, Math.max(1, Math.round(22 * alpha)), 2, 1, faded(WHITE));
        button(ctx, "Обновить", 367, 10, 81, 22, mx, my, false);

        var covers = Catalog.covers;
        float max = maxScroll(covers.size());
        targetScroll = Math.clamp(targetScroll, 0f, max);
        scroll = Math.clamp(scroll + (targetScroll - scroll) * Math.min(1f, dt * 14f), 0f, max);
        ctx.enableScissor(GRID - 3, GRID_TOP - 3, WIDTH - 5, GRID_BOTTOM + 3);
        if (covers.isEmpty()) {
            label(ctx, Catalog.failed ? "Каталог недоступен" : "Загрузка обложек…", GRID, 58, MUTED);
        }
        int first = Math.max(0, (int) (scroll / (CARD_HEIGHT + GAP))) * COLUMNS;
        for (int i = first; i < covers.size(); i++) {
            int x = GRID + i % COLUMNS * (CARD_WIDTH + GAP);
            int y = cardY(i);
            if (y >= GRID_BOTTOM + 3) break;
            var cover = covers.get(i);
            boolean active = cover.id().equals(ProfileCovers.selected);
            boolean hot = my >= GRID_TOP && my < GRID_BOTTOM && inside(mx, my, x, y, CARD_WIDTH, CARD_HEIGHT);
            drawCard(ctx, now, cover, x, y, active, hot);
        }
        ctx.disableScissor();
        if (max > 0) {
            int track = GRID_BOTTOM - GRID_TOP;
            int thumb = Math.max(18, Math.round(track * track / (track + max)));
            int pos = GRID_TOP + Math.round((track - thumb) * scroll / max);
            rounded(ctx, 453, pos, 2, thumb, 1, faded(white(150)));
        }
    }

    private void drawCard(GuiGraphicsExtractor ctx, long now, Catalog.Cover cover,
                          int x, int y, boolean active, boolean hot) {
        float hover = hover(cover.id(), hot);
        int drawY = y - Math.round(hover * 2);
        rounded(ctx, x, drawY, CARD_WIDTH, CARD_HEIGHT, 8,
                faded(active ? WHITE : white(55 + Math.round(83 * hover))));
        rounded(ctx, x + 1, drawY + 1, CARD_WIDTH - 2, CARD_HEIGHT - 2, 7,
                faded(BLACK));
        rounded(ctx, x + 1, drawY + 1, CARD_WIDTH - 2, CARD_HEIGHT - 2, 7,
                faded(white(14 + Math.round(14 * hover))));
        boolean animated = cover.frames().size() > 1;
        var frame = Catalog.texture(cover, now);
        if (frame == null) {
            rounded(ctx, x + 4, drawY + 4, 92, 47, 4, faded(white(15)));
        } else {
            ctx.blit(RenderPipelines.GUI_TEXTURED, frame, x + 4, drawY + 4,
                    0, 4, 92, 47, Catalog.TEXTURE_WIDTH, Catalog.TEXTURE_HEIGHT - 4,
                    Catalog.TEXTURE_WIDTH, Catalog.TEXTURE_HEIGHT, faded(WHITE));
        }
        if (animated) label(ctx, "Анимация", x + 6, drawY + 54, active ? WHITE : MUTED);
        if (active) {
            rounded(ctx, x + 88, drawY + 56, 5, 5, 2, faded(WHITE));
        }
    }

    private void label(GuiGraphicsExtractor ctx, String text, int x, int y, int color) {
        if (alpha <= 0.04f) return;
        ctx.text(font, text, x, y, faded(color), false);
    }

    private void button(GuiGraphicsExtractor ctx, String text, int x, int y, int w, int h,
                        double mx, double my, boolean active) {
        float hover = hover(text, inside(mx, my, x, y, w, h));
        rounded(ctx, x, y, w, h, 7, faded(active ? WHITE : white(70 + Math.round(55 * hover))));
        rounded(ctx, x + 1, y + 1, w - 2, h - 2, 6,
                faded(active ? WHITE : BLACK));
        if (!active) rounded(ctx, x + 1, y + 1, w - 2, h - 2, 6, faded(white(18 + Math.round(28 * hover))));
        label(ctx, text, x + (w - font.width(text)) / 2, y + (h - 11) / 2,
                active ? BLACK : WHITE);
    }

    private static void rounded(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int radius, int color) {
        SmoothShape.draw(ctx, x, y, w, h, radius, color);
    }

    private float hover(String id, boolean hot) {
        float previous = hovers.getOrDefault(id, 0f);
        float value = previous + ((hot && !closing ? 1f : 0f) - previous) * Math.min(1f, dt * 12f);
        hovers.put(id, value);
        return value;
    }

    private int faded(int color) {
        return (Math.round((color >>> 24) * alpha) << 24) | (color & 0x00ffffff);
    }

    private static int white(int opacity) {
        return (opacity << 24) | 0x00ffffff;
    }

    private static float unit(float value) {
        return Math.clamp(value, 0f, 1f);
    }

    private int cardY(int index) {
        return GRID_TOP + index / COLUMNS * (CARD_HEIGHT + GAP) - (int) scroll;
    }

    private static float maxScroll(int count) {
        int rows = (count + COLUMNS - 1) / COLUMNS;
        return Math.max(0, rows * (CARD_HEIGHT + GAP) - GAP - (GRID_BOTTOM - GRID_TOP));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        double mx = (x - left) / scale;
        double my = (y - top) / scale;
        if (!closing && inside(mx, my, PANEL, 0, WIDTH - PANEL, HEIGHT)) {
            targetScroll = Math.clamp(targetScroll - (float) vertical * 42f, 0f, maxScroll(Catalog.covers.size()));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        int button = event.button();
        if (button != 0 || closing) return false;
        x = (x - left) / scale;
        y = (y - top) / scale;
        if (inside(x, y, 367, 10, 81, 22)) {
            Catalog.retry();
            return true;
        }
        if (inside(x, y, 8, 218, 96, 23)) {
            ProfileCovers.select("");
            return true;
        }
        if (y < GRID_TOP || y >= GRID_BOTTOM) return false;
        var covers = Catalog.covers;
        for (int i = 0; i < covers.size(); i++) {
            if (inside(x, y, GRID + i % COLUMNS * (CARD_WIDTH + GAP), cardY(i), CARD_WIDTH, CARD_HEIGHT)) {
                var cover = covers.get(i);
                ProfileCovers.select(cover.id());
                Catalog.preload(cover);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (ProfileCovers.isGalleryKey(event)) {
            onClose();
            return true;
        }
        if (!closing && key == InputConstants.KEY_R) {
            Catalog.retry();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        closing = true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && y >= top && x < left + width && y < top + height;
    }
}
