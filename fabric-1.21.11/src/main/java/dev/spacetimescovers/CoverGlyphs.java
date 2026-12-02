package dev.spacetimescovers;

public final class CoverGlyphs {
    private CoverGlyphs() {}

    public static boolean background(int c) {
        return c == 'B' || c == 'E' || (c >= 'F' && c <= 'H')
                || (c >= 'M' && c <= 'Z') || (c >= 'b' && c <= 'y')
                || c == 0xe900 || c == 0xe903 || c == 0xe904;
    }

    public static boolean animationLayer(int c) {
        return (c >= 0xe400 && c <= 0xe40f) || (c >= 0xe500 && c <= 0xe526)
                || (c >= 0xe600 && c <= 0xe605) || (c >= 0xe700 && c <= 0xe703)
                || c == 0xe901 || c == 0xe902;
    }
}
