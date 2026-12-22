package com.dwinovo.chiikawa.client.screen;

import com.dwinovo.chiikawa.client.ui.mc.GuiSurface;
import com.dwinovo.chiikawa.client.ui.mc.UiButton;
import com.dwinovo.chiikawa.entity.PetNames;
import com.dwinovo.chiikawa.network.PetPayloads.PetNamePayload;
import com.dwinovo.chiikawa.platform.Services;
import com.dwinovo.chiikawa.ui.UiStyle;
import com.dwinovo.chiikawa.ui.widget.TitledPanel;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Opens when a player has tamed a pet, to name it. A small panel with the name in a box, filled in with what the pet is
 * called now: Enter or the first button keeps what is typed, and Escape or the second leaves the pet's name as it was. A
 * name of nothing but spaces is the name the pet has, too. What is typed is only asked of the server, which decides.
 */
public class PetNameScreen extends Screen {
    private static final int WIDTH = 200;
    private static final int BOX_H = 20;

    private final int pet;
    private final String current;
    private EditBox box;
    private int leftPos;
    private int topPos;
    private int panelHeight;

    /**
     * @param pet the pet's entity id
     * @param current what the pet is called now, which the box starts with
     */
    public PetNameScreen(int pet, String current) {
        super(Component.translatable("screen.chiikawa.pet_name"));
        this.pet = pet;
        this.current = current;
    }

    @Override
    protected void init() {
        this.panelHeight = UiStyle.TITLE_H + UiStyle.PAD + BOX_H + UiStyle.GAP_SECTION + UiStyle.CONTROL_H + UiStyle.PAD;
        this.leftPos = (this.width - WIDTH) / 2;
        this.topPos = PanelFit.top(this.height, panelHeight);
        int x = leftPos + UiStyle.PAD;
        int inner = WIDTH - 2 * UiStyle.PAD;

        this.box = new EditBox(this.font, x, TitledPanel.contentY(topPos), inner, BOX_H, this.title);
        box.setMaxLength(PetNames.MAX_LENGTH);
        box.setValue(current);
        // Everything is picked, so that typing a name replaces the one there.
        box.moveCursorToEnd();
        box.setHighlightPos(0);
        addRenderableWidget(box);
        setInitialFocus(box);

        int buttonY = topPos + panelHeight - UiStyle.PAD - UiStyle.CONTROL_H;
        int half = (inner - UiStyle.GAP) / 2;
        addRenderableWidget(UiButton.text(x, buttonY, half, UiStyle.CONTROL_H,
            Component.translatable("screen.chiikawa.pet_name.confirm"), this::confirm));
        addRenderableWidget(UiButton.text(x + half + UiStyle.GAP, buttonY, inner - half - UiStyle.GAP, UiStyle.CONTROL_H,
            Component.translatable("screen.chiikawa.pet_name.later"), this::onClose));
    }

    /** Asks the server for the name typed, unless it is nothing or what the pet has, and puts the screen away. */
    private void confirm() {
        Optional<String> name = PetNames.clean(box.getValue());
        if (name.isPresent() && !name.get().equals(current)) {
            Services.NETWORK.sendToServer(new PetNamePayload(pet, name.get()));
        }
        onClose();
    }

    /** The panel, drawn right after the game dims what is behind the screen and before the widgets, as the board's is. */
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics);
        TitledPanel.draw(new GuiSurface(graphics, this.font), leftPos, topPos, WIDTH, panelHeight, this.title.getString());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER) {
            confirm();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
