package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.client.ui.PetStatusText;
import com.dwinovo.chiikawa.client.ui.mc.GuiSurface;
import com.dwinovo.chiikawa.client.ui.mc.ItemIcon;
import com.dwinovo.chiikawa.client.ui.mc.UiButton;
import com.dwinovo.chiikawa.network.BoardPayloads;
import com.dwinovo.chiikawa.network.BoardPayloads.BoardAssignPayload;
import com.dwinovo.chiikawa.network.BoardPayloads.BoardFilterPayload;
import com.dwinovo.chiikawa.network.BoardPayloads.BoardSlipsPayload;
import com.dwinovo.chiikawa.network.BoardPayloads.BoardUpgradePayload;
import com.dwinovo.chiikawa.network.BoardPayloads.PetEntry;
import com.dwinovo.chiikawa.network.BoardPayloads.SlipView;
import com.dwinovo.chiikawa.platform.Services;
import com.dwinovo.chiikawa.shop.Wallet;
import com.dwinovo.chiikawa.task.BoardRoster;
import com.dwinovo.chiikawa.task.TaskDifficulty;
import com.dwinovo.chiikawa.ui.DrawSurface;
import com.dwinovo.chiikawa.ui.Rect;
import com.dwinovo.chiikawa.ui.TextClip;
import com.dwinovo.chiikawa.ui.Ui;
import com.dwinovo.chiikawa.ui.UiStyle;
import com.dwinovo.chiikawa.ui.UiTheme;
import com.dwinovo.chiikawa.ui.widget.Badge;
import com.dwinovo.chiikawa.ui.widget.Price;
import com.dwinovo.chiikawa.ui.widget.Slot;
import com.dwinovo.chiikawa.ui.widget.TitledPanel;
import com.dwinovo.chiikawa.ui.widget.Tooltip;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The day's slips on a labor board. The slips themselves are read-only — pets take their
 * own, the owner only looks — so the list is built to be looked at: a row is a picture, a
 * name, how hard it is and a state, and everything else waits under the cursor. What the owner
 * can do here is three things: choose which job's slips the board puts up, from the button in the
 * title bar; set the board aside for up to four of their own pets, from the button beside it; and buy the board a level, under a rule at the bottom, away from the slips, with
 * its price on the button.
 *
 * <p>A board that has more slips up than the window has room for shows as many as fit and
 * scrolls the rest with the wheel.
 */
public class LaborBoardScreen extends Screen {
    private static final int WIDTH = 264;
    /** Room for the word and its price, whichever language it is in. */
    private static final int UPGRADE_MIN_W = 64;
    /** The filter button sits in the title bar, which is a little taller than it. */
    private static final int FILTER_H = 14;
    private static final int FILTER_MIN_W = 56;
    private static final int ASSIGN_MIN_W = 48;
    /** A line of the filter's list of jobs. */
    private static final int MENU_ROW_H = 14;
    private static final int BAR_W = 3;
    private static final String ARROW = "\u25BC ";

    private final BlockPos board;
    private final int level;
    private final int daily;
    private final BoardPayloads.NextLevel next;
    private final int price;
    private final List<SlipView> slips;
    /** Which job the board puts slips up for now; empty while it puts up every job's. */
    private final Optional<ResourceLocation> filter;
    /** What the filter can be: every job first, then the jobs the board has slips for. */
    private final List<Optional<ResourceLocation>> options = new ArrayList<>();
    /** What the upgrade is paid in: pictured on the button, named in the tooltip. */
    private final ItemStack coin = Wallet.coins(1);
    private int leftPos;
    private int topPos;
    private int panelHeight;
    private int contentY;
    private int footerY;
    /** How many rows are shown at once, and which slip is the first of them. */
    private int visible;
    private int scroll;
    private boolean menuOpen;
    private Rect filterArea = new Rect(0, 0, 0, 0);
    /** The pets the board is set aside for, none while it is open to any, and the viewer's own pets near it that could be added. */
    private final List<PetEntry> assigned;
    private final List<PetEntry> nearby;
    private List<RosterRow> rosterRows = List.of();
    private boolean assignOpen;
    private Rect assignArea = new Rect(0, 0, 0, 0);

    public LaborBoardScreen(BoardSlipsPayload payload) {
        super(Component.translatable("screen.chiikawa.labor_board"));
        this.board = payload.board();
        this.level = payload.level();
        this.daily = payload.daily();
        this.next = payload.next();
        this.price = next.price();
        this.slips = payload.slips();
        this.filter = payload.filter();
        this.assigned = payload.assigned();
        this.nearby = payload.nearby();
        options.add(Optional.empty());
        payload.filters().forEach(job -> options.add(Optional.of(job)));
    }

    @Override
    protected void init() {
        this.visible = BoardLayout.visibleRows(this.height, slips.size());
        this.scroll = Mth.clamp(scroll, 0, maxScroll());
        this.menuOpen = false;
        this.assignOpen = false;
        this.rosterRows = rosterRows();
        this.panelHeight = BoardLayout.panelHeight(visible);
        this.leftPos = (this.width - WIDTH) / 2;
        this.topPos = PanelFit.top(this.height, panelHeight);
        this.contentY = TitledPanel.contentY(topPos);
        this.footerY = topPos + panelHeight - UiStyle.PAD - UiStyle.CONTROL_H;
        clearWidgets();
        addRenderableWidget(filterButton());
        addRenderableWidget(assignButton());
        if (price > 0) {
            addRenderableWidget(upgradeButton());
        }
    }

    private int maxScroll() {
        return Math.max(0, slips.size() - visible);
    }

    /** The word for one choice of the filter: the job's name, or every job's. */
    private static Component optionName(Optional<ResourceLocation> job) {
        return job.map(PetStatusText::jobName)
            .orElseGet(() -> Component.translatable("screen.chiikawa.labor_board.filter.all"));
    }

    /** The button in the title bar that opens the list of jobs: wide enough for the longest of them, so it does not change size as it is set. */
    private UiButton filterButton() {
        int widest = options.stream().mapToInt(job -> this.font.width(ARROW + optionName(job).getString())).max().orElse(0);
        int width = Math.max(FILTER_MIN_W, widest + 2 * UiStyle.PAD);
        int countWidth = slips.isEmpty() ? 0 : this.font.width(countText()) + UiStyle.GAP;
        int x = leftPos + WIDTH - UiStyle.PAD - countWidth - width;
        int y = UiStyle.centerIn(topPos, UiStyle.TITLE_H, FILTER_H);
        this.filterArea = new Rect(x, y, width, FILTER_H);
        Component label = Component.literal(ARROW).append(optionName(filter));
        return UiButton.text(x, y, width, FILTER_H, label, () -> {
            menuOpen = !menuOpen;
            assignOpen = false;
        });
    }

    private String countText() {
        return Component.translatable("screen.chiikawa.labor_board.count", slips.size()).getString();
    }

    /** What the next level costs, on the button that buys it. */
    private UiButton upgradeButton() {
        Component label = Component.translatable("screen.chiikawa.labor_board.upgrade", price);
        int width = Math.max(UPGRADE_MIN_W, Price.width(this.font.width(label)) + 2 * UiStyle.PAD);
        UiButton button = new UiButton(leftPos + WIDTH - UiStyle.PAD - width, footerY, width, UiStyle.CONTROL_H,
            label, (surface, area, argb) -> Price.drawCentered(surface, new ItemIcon(coin), label.getString(), area, argb),
            () -> Services.NETWORK.sendToServer(new BoardUpgradePayload(board)));
        button.active = purse() >= price;
        return button;
    }

    /**
     * The panel, its slips and its footer, drawn right after the game dims what is behind
     * the screen and before the buttons, as the music box draws its own: drawn after
     * it, the panel would cover them.
     */
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics);
        GuiSurface surface = new GuiSurface(graphics, this.font);
        TitledPanel.draw(surface, leftPos, topPos, WIDTH, panelHeight, this.title.getString());
        int right = leftPos + WIDTH - UiStyle.PAD;

        if (slips.isEmpty()) {
            Ui.emptyState(surface, Component.translatable("screen.chiikawa.labor_board.empty").getString(),
                leftPos + WIDTH / 2, UiStyle.centerIn(contentY, UiStyle.ROW_H, surface.lineHeight()));
        } else {
            // How many are up belongs beside the title, not in a row of its own.
            Ui.textRight(surface, countText(), right,
                UiStyle.centerIn(topPos, UiStyle.TITLE_H, surface.lineHeight()), UiTheme.TEXT_MUTED);
            for (int row = 0; row < visible && scroll + row < slips.size(); row++) {
                Rect area = rowAt(row);
                drawRow(surface, slips.get(scroll + row), area, !menuOpen && !assignOpen && area.contains(mouseX, mouseY));
            }
            drawScrollBar(surface);
        }
        // A board with nothing on it today can still be paid up.
        drawFooter(surface);
    }

    /** The buttons over the panel, then whatever the cursor is asking about over them. */
    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.20.1's Screen.render draws only the widgets: the background, and the panel on
        // it, go first, as vanilla's own screens draw theirs.
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        GuiSurface surface = new GuiSurface(graphics, this.font);
        if (menuOpen) {
            surface.onTop(() -> drawMenu(surface, mouseX, mouseY));
            return;
        }
        if (assignOpen) {
            surface.onTop(() -> drawRosterMenu(surface, mouseX, mouseY));
            return;
        }
        if (assignArea.contains(mouseX, mouseY)) {
            surface.onTop(() -> Tooltip.draw(surface, rosterDetail(), mouseX, mouseY, this.width, this.height));
            return;
        }
        if (filterArea.contains(mouseX, mouseY)) {
            surface.onTop(() -> Tooltip.draw(surface, filterDetail(), mouseX, mouseY, this.width, this.height));
            return;
        }
        hovered(mouseX, mouseY).ifPresent(slip -> surface.onTop(() ->
            Tooltip.draw(surface, detail(slip), mouseX, mouseY, this.width, this.height)));
        if (footer().contains(mouseX, mouseY)) {
            surface.onTop(() -> Tooltip.draw(surface, upgradeDetail(), mouseX, mouseY, this.width, this.height));
        }
    }

    // ---- the filter's list -----------------------------------------------------

    private int menuWidth() {
        int widest = options.stream().mapToInt(job -> this.font.width(optionName(job).getString())).max().orElse(0);
        return Math.max(filterArea.width(), widest + 2 * UiStyle.PAD);
    }

    private Rect menuArea() {
        int width = menuWidth();
        return new Rect(filterArea.right() - width, filterArea.bottom() + 1, width,
            options.size() * MENU_ROW_H + 2 * UiStyle.TIGHT);
    }

    private Rect menuRow(int index) {
        Rect menu = menuArea();
        return new Rect(menu.x() + UiStyle.TIGHT, menu.y() + UiStyle.TIGHT + index * MENU_ROW_H,
            menu.width() - 2 * UiStyle.TIGHT, MENU_ROW_H);
    }

    /** The list of what the board can be set to, over everything else: the one set now is tinted, the one under the cursor blushes. */
    private void drawMenu(DrawSurface surface, int mouseX, int mouseY) {
        Rect menu = menuArea();
        Ui.card(surface, menu.x(), menu.y(), menu.width(), menu.height());
        for (int i = 0; i < options.size(); i++) {
            Rect row = menuRow(i);
            if (options.get(i).equals(filter)) {
                surface.fillRect(row.x(), row.y(), row.width(), row.height(), UiTheme.ACCENT_PALE);
            }
            if (row.contains(mouseX, mouseY)) {
                Ui.rowHighlight(surface, row);
            }
            surface.drawText(optionName(options.get(i)).getString(), row.x() + UiStyle.GAP,
                UiStyle.centerIn(row.y(), row.height(), surface.lineHeight()), UiTheme.TEXT);
        }
    }

    /** What the filter is and does, under the cursor: it is a word on a button until then. */
    private List<String> filterDetail() {
        List<String> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.chiikawa.labor_board.filter.showing", optionName(filter).getString())
            .getString());
        lines.add(Component.translatable("screen.chiikawa.labor_board.filter.hint").getString());
        lines.add(Component.translatable("screen.chiikawa.labor_board.filter.reroll").getString());
        return lines;
    }

    /** Asks the server to set the board to this choice; the screen is sent back as the board then stands. */
    private void choose(Optional<ResourceLocation> job) {
        menuOpen = false;
        if (!job.equals(filter)) {
            Services.NETWORK.sendToServer(new BoardFilterPayload(board, job));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (assignOpen) {
            for (int i = 0; i < rosterRows.size(); i++) {
                RosterRow row = rosterRows.get(i);
                if (row.clickable() && rosterRow(i).contains((int) mouseX, (int) mouseY)) {
                    assignOpen = false;
                    Services.NETWORK.sendToServer(new BoardAssignPayload(board, row.pet(), row.add()));
                    return true;
                }
            }
            // A click anywhere else puts the list away and does nothing more, the button's own included.
            assignOpen = false;
            return true;
        }
        if (menuOpen) {
            for (int i = 0; i < options.size(); i++) {
                if (menuRow(i).contains((int) mouseX, (int) mouseY)) {
                    choose(options.get(i));
                    return true;
                }
            }
            // A click anywhere else puts the list away and does nothing more, the filter's own button included.
            menuOpen = false;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if ((menuOpen || assignOpen) && keyCode == InputConstants.KEY_ESCAPE) {
            menuOpen = false;
            assignOpen = false;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (!menuOpen && !assignOpen && maxScroll() > 0) {
            scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    // ---- the pets the board is set aside for ------------------------------------

    /** One line of the list: a named pet to take off, one of the viewer's own to name, or only a word that says why not. */
    private record RosterRow(String label, UUID pet, boolean add) {
        boolean clickable() {
            return pet != null;
        }
    }

    /** The list as it stands: the named pets first, each to be taken off by a click, then those that could be named. */
    private List<RosterRow> rosterRows() {
        List<RosterRow> rows = new ArrayList<>();
        for (PetEntry named : assigned) {
            rows.add(new RosterRow("- " + named.name(), named.id(), false));
        }
        if (assigned.size() >= BoardRoster.MAX) {
            rows.add(new RosterRow(Component.translatable("screen.chiikawa.labor_board.roster.full", BoardRoster.MAX)
                .getString(), null, false));
        } else if (nearby.isEmpty()) {
            rows.add(new RosterRow(Component.translatable("screen.chiikawa.labor_board.roster.none_nearby").getString(),
                null, false));
        } else {
            for (PetEntry pet : nearby) {
                rows.add(new RosterRow("+ " + pet.name(), pet.id(), true));
            }
        }
        return rows;
    }

    /** The button beside the filter that opens the list: how many pets the board is set aside for, out of how many it can be. */
    private UiButton assignButton() {
        Component label = Component.translatable("screen.chiikawa.labor_board.roster.button", assigned.size(),
            BoardRoster.MAX);
        int width = Math.max(ASSIGN_MIN_W, this.font.width(label.getString()) + 2 * UiStyle.PAD);
        int x = filterArea.x() - UiStyle.GAP - width;
        this.assignArea = new Rect(x, filterArea.y(), width, FILTER_H);
        return UiButton.text(x, filterArea.y(), width, FILTER_H, label, () -> {
            assignOpen = !assignOpen;
            menuOpen = false;
        });
    }

    private Rect rosterMenuArea() {
        int widest = rosterRows.stream().mapToInt(row -> this.font.width(row.label())).max().orElse(0);
        int width = Math.max(assignArea.width(), widest + 2 * UiStyle.PAD);
        int x = Math.min(assignArea.x(), leftPos + WIDTH - width);
        return new Rect(x, assignArea.bottom() + 1, width, rosterRows.size() * MENU_ROW_H + 2 * UiStyle.TIGHT);
    }

    private Rect rosterRow(int index) {
        Rect menu = rosterMenuArea();
        return new Rect(menu.x() + UiStyle.TIGHT, menu.y() + UiStyle.TIGHT + index * MENU_ROW_H,
            menu.width() - 2 * UiStyle.TIGHT, MENU_ROW_H);
    }

    /** The list over everything else: a line that can be clicked blushes under the cursor, one that only says something is quiet. */
    private void drawRosterMenu(DrawSurface surface, int mouseX, int mouseY) {
        Rect menu = rosterMenuArea();
        Ui.card(surface, menu.x(), menu.y(), menu.width(), menu.height());
        for (int i = 0; i < rosterRows.size(); i++) {
            RosterRow line = rosterRows.get(i);
            Rect row = rosterRow(i);
            if (line.clickable() && row.contains(mouseX, mouseY)) {
                Ui.rowHighlight(surface, row);
            }
            surface.drawText(line.label(), row.x() + UiStyle.GAP,
                UiStyle.centerIn(row.y(), row.height(), surface.lineHeight()),
                line.clickable() ? UiTheme.TEXT : UiTheme.TEXT_MUTED);
        }
    }

    /** What the button is and does, under the cursor, and who the board is set aside for. */
    private List<String> rosterDetail() {
        List<String> lines = new ArrayList<>();
        lines.add(Component.translatable(assigned.isEmpty() ? "screen.chiikawa.labor_board.roster.mode_all"
            : "screen.chiikawa.labor_board.roster.mode_named").getString());
        for (PetEntry named : assigned) {
            lines.add("- " + named.name());
        }
        lines.add(Component.translatable("screen.chiikawa.labor_board.roster.hint").getString());
        return lines;
    }

    // ---- the footer ------------------------------------------------------------

    /**
     * How far the board has been paid up, and what that buys — a level is a number until
     * it is said in slips a day, so it is said in slips a day.
     */
    private void drawFooter(DrawSurface surface) {
        Ui.divider(surface, leftPos + UiStyle.PAD, footerY - UiStyle.GAP_SECTION / 2, WIDTH - 2 * UiStyle.PAD);
        String badge = Component.translatable("screen.chiikawa.labor_board.level", level).getString();
        Badge.draw(surface, badge, leftPos + UiStyle.PAD,
            UiStyle.centerIn(footerY, UiStyle.CONTROL_H, Badge.height(surface)), UiTheme.ACCENT);
        String perDay = Component.translatable("screen.chiikawa.labor_board.daily", daily).getString();
        surface.drawText(perDay, leftPos + UiStyle.PAD + Badge.width(surface, badge) + UiStyle.GAP,
            UiStyle.centerIn(footerY, UiStyle.CONTROL_H, surface.lineHeight()), UiTheme.TEXT_MUTED);
        if (price <= 0) {
            Ui.textRight(surface, Component.translatable("screen.chiikawa.labor_board.max_level").getString(),
                leftPos + WIDTH - UiStyle.PAD,
                UiStyle.centerIn(footerY, UiStyle.CONTROL_H, surface.lineHeight()), UiTheme.TEXT_MUTED);
        }
    }

    /** What a level is worth, and whether the owner can afford the next one. */
    private List<String> upgradeDetail() {
        List<String> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.chiikawa.labor_board.level", level).getString());
        lines.add(Component.translatable("screen.chiikawa.labor_board.daily", daily).getString());
        if (price > 0) {
            lines.add(Component.translatable("screen.chiikawa.labor_board.upgrade_hint", level + 1, next.daily())
                .getString());
            for (ResourceLocation type : next.unlocks()) {
                lines.add(Component.translatable("screen.chiikawa.labor_board.unlocks", PetStatusText.taskName(type))
                    .getString());
            }
            for (TaskDifficulty difficulty : TaskDifficulty.values()) {
                if (difficulty.minLevel() == level + 1) {
                    lines.add(Component.translatable("screen.chiikawa.labor_board.unlocks_difficulty",
                        difficultyName(difficulty)).getString());
                }
            }
            lines.add(Component.translatable("screen.chiikawa.labor_board.purse", purse(), coin.getHoverName()).getString());
        } else {
            lines.add(Component.translatable("screen.chiikawa.labor_board.max_level").getString());
        }
        return lines;
    }

    private Rect footer() {
        return new Rect(leftPos + UiStyle.PAD, footerY, WIDTH - 2 * UiStyle.PAD, UiStyle.CONTROL_H);
    }

    /** How much money the owner is carrying, which is what a price is measured against. */
    private static int purse() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null ? 0 : Wallet.count(minecraft.player.getInventory());
    }

    // ---- the rows --------------------------------------------------------------

    /** The place of the {@code row}th row shown, counted from the first shown; narrower when a bar takes room beside them. */
    private Rect rowAt(int row) {
        int bar = maxScroll() > 0 ? BAR_W + UiStyle.GAP : 0;
        return new Rect(leftPos + UiStyle.PAD, contentY + row * (UiStyle.ROW_H + UiStyle.GAP),
            WIDTH - 2 * UiStyle.PAD - bar, UiStyle.ROW_H);
    }

    /** How far down the list the rows shown are, when there are more than fit. */
    private void drawScrollBar(DrawSurface surface) {
        if (maxScroll() <= 0) {
            return;
        }
        int x = leftPos + WIDTH - UiStyle.PAD - BAR_W;
        int height = visible * UiStyle.ROW_H + (visible - 1) * UiStyle.GAP;
        surface.fillRect(x, contentY, BAR_W, height, UiTheme.DIVIDER);
        int thumb = Math.max(UiStyle.LINE, height * visible / slips.size());
        int at = contentY + (height - thumb) * scroll / maxScroll();
        surface.fillRect(x, at, BAR_W, thumb, UiTheme.ACCENT);
    }

    /** What a difficulty is called: a word a badge can hold. */
    private static Component difficultyName(TaskDifficulty difficulty) {
        return Component.translatable("screen.chiikawa.labor_board.difficulty." + difficulty.id());
    }

    /** The ink of a difficulty's badge: quiet when it is easy, louder as it gets harder. */
    private static int difficultyColor(TaskDifficulty difficulty) {
        return switch (difficulty) {
            case EASY -> UiTheme.SUCCESS;
            case NORMAL -> UiTheme.TEXT_MUTED;
            case HARD -> 0xFFD9902F;
            case EXPERT -> 0xFFC4483F;
        };
    }

    /**
     * What the owner is at the board to find out: what the work is (its icon), what it is
     * called, whose job it is, how hard it is and how much of it, and whether anyone has it yet. Which job may
     * take a slip decides whether it is any of this owner's business at all, so it is read
     * off the row rather than hunted for — quiet, beside the name, since the name is what
     * tells two rows apart. Only the taker's name waits in {@link #detail}.
     */
    private void drawRow(DrawSurface surface, SlipView slip, Rect row, boolean hovered) {
        if (hovered) {
            Ui.rowHighlight(surface, row);
        }
        Slot.draw(surface, ItemIcon.of(slip.icon()), row.x(), UiStyle.centerIn(row.y(), row.height(), UiStyle.SLOT));

        boolean taken = !slip.taker().isEmpty();
        String state = Component.translatable(taken
            ? "screen.chiikawa.labor_board.taken"
            : "screen.chiikawa.labor_board.open").getString();
        int stateWidth = Badge.width(surface, state);
        Badge.draw(surface, state, row.right() - stateWidth,
            UiStyle.centerIn(row.y(), row.height(), Badge.height(surface)),
            taken ? UiTheme.SUCCESS : UiTheme.TEXT_MUTED);

        String difficulty = difficultyName(slip.difficulty()).getString();
        int difficultyWidth = Badge.width(surface, difficulty);
        int difficultyRight = row.right() - stateWidth - UiStyle.GAP;
        Badge.draw(surface, difficulty, difficultyRight - difficultyWidth,
            UiStyle.centerIn(row.y(), row.height(), Badge.height(surface)), difficultyColor(slip.difficulty()));

        String amount = PetStatusText.taskAmount(slip.type(), slip.target()).getString();
        int amountRight = difficultyRight - difficultyWidth - UiStyle.GAP;
        Ui.textRight(surface, amount, amountRight,
            UiStyle.centerIn(row.y(), row.height(), surface.lineHeight()), UiTheme.TEXT_MUTED);

        String forJob = Component.translatable("screen.chiikawa.labor_board.for_job",
            PetStatusText.jobName(slip.capability())).getString();
        int nameX = row.x() + UiStyle.SLOT + UiStyle.GAP;
        int textY = UiStyle.centerIn(row.y(), row.height(), surface.lineHeight());
        int nameRoom = amountRight - surface.textWidth(amount) - UiStyle.GAP
            - surface.textWidth(forJob) - UiStyle.GAP - nameX;
        // The name gives way first: whose job it is stays whole, or the row stops answering
        // the question it is there to answer.
        String name = TextClip.clip(PetStatusText.taskName(slip.type()).getString(), nameRoom, surface::textWidth);
        surface.drawText(name, nameX, textY, UiTheme.TEXT);
        surface.drawText(forJob, nameX + surface.textWidth(name) + UiStyle.GAP, textY, UiTheme.TEXT_MUTED);
    }

    /** The slip in full, including the one thing a row has no room for: who took it. */
    private static List<String> detail(SlipView slip) {
        List<String> lines = new ArrayList<>();
        lines.add(PetStatusText.taskName(slip.type()).getString());
        lines.add(Component.translatable("screen.chiikawa.labor_board.for_job",
            PetStatusText.jobName(slip.capability())).getString());
        lines.add(Component.translatable("screen.chiikawa.labor_board.difficulty", difficultyName(slip.difficulty()))
            .getString());
        lines.add(PetStatusText.taskAmount(slip.type(), slip.target()).getString());
        lines.add(slip.taker().isEmpty()
            ? Component.translatable("screen.chiikawa.labor_board.open").getString()
            : Component.translatable("screen.chiikawa.labor_board.taken_by", slip.taker()).getString());
        return lines;
    }

    private Optional<SlipView> hovered(int mouseX, int mouseY) {
        for (int row = 0; row < visible && scroll + row < slips.size(); row++) {
            if (rowAt(row).contains(mouseX, mouseY)) {
                return Optional.of(slips.get(scroll + row));
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
