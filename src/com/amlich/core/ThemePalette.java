package com.amlich.core;

/**
 * Three-tier achromatic monochrome palettes (Swiss-Zen Edition).
 * Every color strictly maintains R == G == B (zero blue tint),
 * dark mode uses true OLED black (#000000), and textPrimary/textSecondary/textMuted
 * all pass WCAG 2.1 AA (>= 4.5:1) against both background and surface.
 */
public final class ThemePalette {
    public final boolean isDark;
    public final int background;
    public final int surface;
    public final int surfaceElevated;
    public final int border;
    public final int ripple;
    public final int textPrimary;
    public final int textSecondary;
    public final int textMuted;
    public final int textDisabled;
    public final int accentBg;
    public final int accentText;

    private ThemePalette(boolean isDark,
                         int background,
                         int surface,
                         int surfaceElevated,
                         int border,
                         int ripple,
                         int textPrimary,
                         int textSecondary,
                         int textMuted,
                         int textDisabled,
                         int accentBg,
                         int accentText) {
        this.isDark = isDark;
        this.background = background;
        this.surface = surface;
        this.surfaceElevated = surfaceElevated;
        this.border = border;
        this.ripple = ripple;
        this.textPrimary = textPrimary;
        this.textSecondary = textSecondary;
        this.textMuted = textMuted;
        this.textDisabled = textDisabled;
        this.accentBg = accentBg;
        this.accentText = accentText;
    }

    /** True OLED black dark theme (#000000), pure neutral grayscale, WCAG AA >= 4.5:1. */
    public static final ThemePalette DARK = new ThemePalette(
            true,
            0xFF000000, // background: gray-0 (pure OLED black)
            0xFF0F0F0F, // surface: gray-6
            0xFF1A1A1A, // surfaceElevated: gray-10
            0xFF2B2B2B, // border: gray-17
            0xFF2E2E2E, // ripple: pressed touch feedback
            0xFFFFFFFF, // textPrimary: 21.0:1 on black
            0xFFBDBDBD, // textSecondary: 11.1:1 on black
            0xFF8F8F8F, // textMuted: 6.4:1 on black, 5.8:1 on surface
            0xFF595959, // textDisabled: faded out-of-month numerals
            0xFFFFFFFF, // accentBg: inverted white
            0xFF000000  // accentText: black on white
    );

    /** Clean paper-white light theme (#FFFFFF), pure neutral grayscale, WCAG AA >= 4.5:1. */
    public static final ThemePalette LIGHT = new ThemePalette(
            false,
            0xFFFFFFFF, // background: gray-100 (pure white)
            0xFFF4F4F4, // surface: gray-96
            0xFFEAEAEA, // surfaceElevated: gray-92
            0xFFD6D6D6, // border: gray-84
            0xFFDFDFDF, // ripple: pressed touch feedback
            0xFF000000, // textPrimary: 21.0:1 on white
            0xFF424242, // textSecondary: 10.1:1 on white
            0xFF666666, // textMuted: 5.7:1 on white, 5.2:1 on surface
            0xFF9E9E9E, // textDisabled: faded out-of-month numerals
            0xFF000000, // accentBg: inverted black
            0xFFFFFFFF  // accentText: white on black
    );

    public static ThemePalette of(boolean dark) {
        return dark ? DARK : LIGHT;
    }
}
