package com.amlich.core;

/**
 * Strictly monochrome black-and-white color palettes.
 * Every single color maintains R == G == B so dark mode is pure #000000 black with ZERO blue tint.
 */
public final class ThemePalette {
    public final boolean isDark;
    public final int background;
    public final int surface;
    public final int surfaceElevated;
    public final int border;
    public final int textPrimary;
    public final int textSecondary;
    public final int textMuted;
    public final int accentBg;
    public final int accentText;

    private ThemePalette(boolean isDark,
                         int background,
                         int surface,
                         int surfaceElevated,
                         int border,
                         int textPrimary,
                         int textSecondary,
                         int textMuted,
                         int accentBg,
                         int accentText) {
        this.isDark = isDark;
        this.background = background;
        this.surface = surface;
        this.surfaceElevated = surfaceElevated;
        this.border = border;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.accentBg = accentBg;
        this.accentText = accentText;
    }

    /** True OLED black dark theme (#000000), pure neutral grayscale, no blue hue. */
    public static final ThemePalette DARK = new ThemePalette(
            true,
            0xFF000000, // background: pure black
            0xFF0A0A0A, // surface: near-black card
            0xFF141414, // surfaceElevated: inputs / pills
            0xFF262626, // border: subtle dark gray hairline
            0xFFFFFFFF, // textPrimary: pure white
            0xFFB8B8B8, // textSecondary: neutral light gray
            0xFF707070, // textMuted: neutral mid gray
            0xFFFFFFFF, // accentBg: white (selected cell / primary button)
            0xFF000000  // accentText: black on white
    );

    /** Clean high-contrast light theme (#FFFFFF), pure neutral grayscale. */
    public static final ThemePalette LIGHT = new ThemePalette(
            false,
            0xFFFFFFFF, // background: pure white
            0xFFF5F5F5, // surface: soft neutral card
            0xFFEBEBEB, // surfaceElevated: inputs / pills
            0xFFD9D9D9, // border: neutral hairline
            0xFF000000, // textPrimary: pure black
            0xFF4D4D4D, // textSecondary: neutral dark gray
            0xFF8A8A8A, // textMuted: neutral mid gray
            0xFF000000, // accentBg: black (selected cell / primary button)
            0xFFFFFFFF  // accentText: white on black
    );

    public static ThemePalette of(boolean dark) {
        return dark ? DARK : LIGHT;
    }
}
