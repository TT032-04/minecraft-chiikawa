package com.dwinovo.chiikawa.ui.widget;

import com.dwinovo.chiikawa.ui.DrawSurface;
import com.dwinovo.chiikawa.ui.UiTheme;

/**
 * A pet's hunger, as the row of drumsticks a player already knows how to read, drawn under {@link Hearts} the way
 * the game draws one over the other. Half a drumstick means a point, and one that has been eaten away stays on the
 * row in the shade, so the row's length says what the bar holds and how much of it is left at the same time.
 *
 * <p>Drawn rather than blitted, in the same line as the hearts: an ink outline round a brown drumstick, a spent one
 * pale inside the same outline.
 */
public final class Hunger {
    /** Widest and tallest the shape gets. */
    public static final int SIZE = 7;
    /** Step from one drumstick to the next, a pixel of air between them. */
    public static final int PITCH = SIZE + 1;
    /** The colour of the meat on a drumstick that is not spent. */
    public static final int MEAT = 0xFFE0955B;
    /** The columns a half drumstick fills. */
    private static final int HALF = 4;

    /** The shape: X is the ink line, o the meat, b the bone. */
    private static final String[] SHAPE = {
        "..XXX..",
        ".XoooX.",
        "XoooooX",
        "XoooooX",
        ".XoooXX",
        "..XXXbX",
        ".....XX",
    };

    private Hunger() {
    }

    /** How wide {@link #draw} is for a bar that holds this much. */
    public static int width(int maxFood) {
        return count(maxFood) * PITCH - 1;
    }

    /** One drumstick for every two points, the way the game counts them. */
    public static int count(int maxFood) {
        return Math.max(1, (Math.max(1, maxFood) + 1) / 2);
    }

    public static void draw(DrawSurface surface, int x, int y, int food, int maxFood) {
        int sticks = count(maxFood);
        for (int i = 0; i < sticks; i++) {
            int left = food - i * 2;
            stick(surface, x + i * PITCH, y, left >= 2 ? SIZE : left == 1 ? HALF : 0);
        }
    }

    /** One drumstick, brown up to column {@code filled} and pale after it. */
    private static void stick(DrawSurface surface, int x, int y, int filled) {
        for (int row = 0; row < SHAPE.length; row++) {
            String line = SHAPE[row];
            for (int column = 0; column < line.length(); column++) {
                char c = line.charAt(column);
                if (c == 'X') {
                    surface.fillRect(x + column, y + row, 1, 1, UiTheme.INK);
                } else if (c == 'o') {
                    surface.fillRect(x + column, y + row, 1, 1, column < filled ? MEAT : UiTheme.SURFACE);
                } else if (c == 'b') {
                    surface.fillRect(x + column, y + row, 1, 1, filled > 0 ? UiTheme.HIGHLIGHT : UiTheme.SURFACE);
                }
            }
        }
    }
}
