package com.dwinovo.chiikawa.entity.brain.errand.step;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.anim.PetAction;
import com.dwinovo.chiikawa.entity.brain.errand.run.Handle;
import com.dwinovo.chiikawa.entity.brain.errand.run.Step;
import com.dwinovo.chiikawa.entity.brain.errand.run.StepStatus;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.dwinovo.chiikawa.utils.Trees;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fells the tree whose foot is at a place: every log joined to it is broken into the pet's bag, as a block the pet
 * breaks is, and anything that does not fit pops out where the log was. The leaves are left to wither as they do
 * when a tree is felled by hand. The tool in the pet's hand wears as much as the work says for the whole tree, not
 * for each log. Counts the logs towards the slip the pet carries, if the work has one. Gives up if the foot is not a
 * tree's after all, or is gone. Done in the tick it takes, so a tree is felled whole or left as it was. It does
 * not look how near the pet is; the walk before it is what brings the pet to the tree.
 */
public final class Fell implements Step {
    private final BlockPos foot;
    private final WorkTarget.Tree tree;
    private final Optional<ResourceLocation> workCounter;
    private final int toolWear;

    /**
     * @param foot the log the tree is felled from
     * @param tree what a tree is, which it is checked against again when the pet gets there
     * @param workCounter the work each log reports, if the work has one
     * @param toolWear how much the tool in the pet's hand wears for the tree, none for none
     */
    public Fell(BlockPos foot, WorkTarget.Tree tree, Optional<ResourceLocation> workCounter, int toolWear) {
        this.foot = foot;
        this.tree = tree;
        this.workCounter = workCounter;
        this.toolWear = toolWear;
    }

    @Override
    public void begin(Handle handle) {
    }

    @Override
    public StepStatus tick(Handle handle) {
        AbstractPet pet = LiveHandle.of(handle).pet();
        if (!(pet.level() instanceof ServerLevel level) || !tree.holds(level, pet, foot)) {
            return StepStatus.gaveUp("gone");
        }
        handle.action(PetAction.HARVEST);
        ItemStack tool = pet.getMainHandItem();
        List<BlockPos> logs = Trees.connectedLogs(level, foot, tree.logs());
        for (BlockPos log : logs) {
            BlockState state = level.getBlockState(log);
            pet.dropResourcesToPetInv(state, level, log, null, tool);
            // The drops were collected above, so the block does not drop them again.
            level.destroyBlock(log, false, pet);
        }
        if (toolWear > 0) {
            // 1.20.1 uses the old Consumer-callback hurtAndBreak signature.
            pet.getMainHandItem().hurtAndBreak(toolWear, pet, worn -> worn.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
        workCounter.ifPresent(counter -> handle.reportWork(counter, logs.size()));
        return StepStatus.DONE;
    }
}
