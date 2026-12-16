package com.dwinovo.chiikawa.data;

import com.dwinovo.chiikawa.task.BoardLevels;
import java.util.List;

/**
 * The generated labor board levels (gameplay doc, section 10): a board puts up three slips
 * a day when it is placed, and each level an owner buys adds one, dearer each time.
 *
 * <p>Every job's slips go up from the first level, so a new board has work, and a filter choice, for
 * every job. What else a level opens up is in the slips' own data: the licence-only advanced weeding
 * from level 2 ({@code PetTaskTypeData}), and the harder difficulties from the levels their
 * {@code TaskDifficulty} names, hard from 3 and expert from 5.
 */
public final class LaborBoardLevelData {
    public static final BoardLevels LEVELS = new BoardLevels(List.of(
        new BoardLevels.Level(3, 0),
        new BoardLevels.Level(4, 16),
        new BoardLevels.Level(5, 32),
        new BoardLevels.Level(6, 48),
        new BoardLevels.Level(7, 72),
        new BoardLevels.Level(8, 96)));

    private LaborBoardLevelData() {
    }
}
