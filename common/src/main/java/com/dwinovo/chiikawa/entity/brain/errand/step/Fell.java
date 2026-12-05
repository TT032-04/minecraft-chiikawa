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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fells the tree whose foot is at a place: the pet chops at the trunk for as long as its axe takes, and then every log
 * joined to the foot is broken into the pet's bag, as a block the pet breaks is, and anything that does not fit pops
 * out where the log was. The leaves are left to wither as they do when a tree is felled by hand. The tool in the pet's
 * hand wears as much as the work says for the whole tree, not for each log. Counts the logs towards the slip the pet
 * carries, if the work has one. Gives up if the foot is not a tree's after all, or is gone, or the pet has been
 * moved too far from it to be chopping at it.
 *
 * <p>How long the chopping takes is worked out as a player's mining is: the speed of the axe in the pet's hand on the
 * log, with its Efficiency enchantment and any Haste the pet has, against how hard the log is. A better axe fells
 * faster, and a tree takes as much longer as it has more logs, see {@link #progressPerTick}. Each stroke plays the log's hit sound and
 * throws chips of it, and the foot log shows the cracks of a block being mined; they are taken away again however the
 * step ends. Nothing in the world is changed until the tree comes down, and that is done in the one tick it takes, so a
 * tree is felled whole or left as it was, and a pet cut off while chopping has broken nothing. It does not look how
 * near the pet is when it begins; the walk before it is what brings the pet to the tree.
 */
public final class Fell implements Step {
    /** The hardness a log has, used where the block says it has none. */
    private static final float DEFAULT_HARDNESS = 2.0F;
    /** What a block's progress is divided by when the tool is right for it, as when a player mines it. */
    private static final float RIGHT_TOOL_DIVISOR = 30.0F;
    /** What it is divided by when the block asks for a tool and the pet's is not it. */
    private static final float WRONG_TOOL_DIVISOR = 100.0F;
    /**
     * How much work each log of the tree is, as a share of the work of one log mined as a player mines it: one, so the
     * felling takes as long as the logs would one after the other, and a tree of twenty logs takes twenty times what one
     * log does with the same axe.
     */
    private static final float WORK_PER_LOG = 1.0F;
    /**
     * The most ticks the chopping lasts, however big the tree and however poor the axe: a tree of the most logs
     * {@link Trees#MAX_LOGS} takes less than this with a wooden axe, and only a pet with no axe at all, felling the biggest
     * tree, is held to it. The errand that fells a tree is given this and the walk to it, see {@code ErrandSettingsData}.
     */
    public static final int LONGEST_CHOPPING = 2400;
    /** How many ticks there are between one stroke and the next. */
    private static final int STROKE_EVERY = 8;
    /** How many ticks there are between looks at whether the tree is still there, which reads many blocks. */
    private static final int LOOK_EVERY = 10;
    /** How far from the foot, squared, the pet may be and still be chopping at it. */
    private static final double TOO_FAR_SQR = 36.0;
    /** The crack stages a block shows while it is mined, 0 to 9. */
    private static final int CRACK_STAGES = 10;
    /** The stage that takes a crack away; also what is held while no crack is shown. */
    private static final int NO_CRACK = -1;

    private final BlockPos foot;
    private final WorkTarget.Tree tree;
    private final Optional<ResourceLocation> workCounter;
    private final int toolWear;

    private List<BlockPos> logs = List.of();
    private float progress;
    private int ticks;
    private int crackShown = NO_CRACK;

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

    /**
     * How much of the felling is done in a tick: one is the whole of it. A log is mined as a player mines one, at the
     * speed of the axe over the hardness of the log over thirty, which is the second and a half a wooden axe takes
     * for one log, and the felling takes that for every log of the tree, so the time is in proportion to how many logs
     * are joined to the foot, and in inverse proportion to how good the axe is.
     *
     * @param destroySpeed the speed of the axe on the log, with Efficiency and Haste
     * @param hardness how hard the log is
     * @param divisor thirty for a tool that is right for the block, a hundred for one that is not
     * @param logCount how many logs the tree has, the foot included
     * @return the share of the felling one tick of chopping does, never less than the longest chopping allows
     */
    public static float progressPerTick(float destroySpeed, float hardness, float divisor, int logCount) {
        float perLog = destroySpeed / Math.max(hardness, 0.1F) / divisor;
        float perTree = perLog / (WORK_PER_LOG * Math.max(logCount, 1));
        return Math.max(perTree, 1.0F / LONGEST_CHOPPING);
    }

    @Override
    public void begin(Handle handle) {
        handle.stopWalking();
    }

    @Override
    public StepStatus tick(Handle handle) {
        AbstractPet pet = LiveHandle.of(handle).pet();
        if (!(pet.level() instanceof ServerLevel level)) {
            return StepStatus.gaveUp("gone");
        }
        BlockState state = level.getBlockState(foot);
        if (!state.is(tree.logs())) {
            return StepStatus.gaveUp("gone");
        }
        if (pet.distanceToSqr(foot.getX() + 0.5, foot.getY() + 0.5, foot.getZ() + 0.5) > TOO_FAR_SQR) {
            return StepStatus.gaveUp("too_far");
        }
        if (ticks % LOOK_EVERY == 0 && !look(level, pet)) {
            return StepStatus.gaveUp("gone");
        }
        handle.lookAt(foot);
        ItemStack tool = pet.getMainHandItem();
        if (ticks % STROKE_EVERY == 0) {
            stroke(handle, level, state);
        }
        ticks++;
        progress += progressPerTick(destroySpeedOf(pet, tool, state), hardnessOf(level, state, foot),
            divisorFor(tool, state), logs.size());
        if (progress < 1.0F) {
            showCrack(level, pet);
            return StepStatus.RUNNING;
        }
        // The tree is looked at once more before it comes down, as it may have changed since the last look.
        if (!look(level, pet)) {
            return StepStatus.gaveUp("gone");
        }
        handle.action(PetAction.HARVEST);
        handle.swing();
        for (BlockPos log : logs) {
            BlockState logState = level.getBlockState(log);
            pet.dropResourcesToPetInv(logState, level, log, null, tool);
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

    @Override
    public void release(Handle handle) {
        // The cracks are the pet's to take away, whether the tree came down or the pet was cut off.
        if (crackShown != NO_CRACK && LiveHandle.of(handle).pet().level() instanceof ServerLevel level) {
            level.destroyBlockProgress(LiveHandle.of(handle).pet().getId(), foot, NO_CRACK);
        }
        crackShown = NO_CRACK;
    }

    @Override
    public boolean holdsGaze() {
        return true;
    }

    /** @return whether the foot is still a tree's; the logs of the tree are read again for how much work it is */
    private boolean look(ServerLevel level, AbstractPet pet) {
        if (!tree.holds(level, pet, foot)) {
            return false;
        }
        logs = Trees.connectedLogs(level, foot, tree.logs());
        return true;
    }

    /** One stroke of the axe: the swing, the sound the log makes when it is hit, and chips flying off it. */
    private void stroke(Handle handle, ServerLevel level, BlockState state) {
        handle.action(PetAction.HARVEST);
        handle.swing();
        SoundType sound = state.getSoundType();
        level.playSound(null, foot, sound.getHitSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 4.0F,
            sound.getPitch() * 0.5F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), foot.getX() + 0.5,
            foot.getY() + 0.5, foot.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.05);
    }

    /** Shows the cracks of the felling as far as it has got, a packet only when the stage is a new one. */
    private void showCrack(ServerLevel level, AbstractPet pet) {
        int stage = Math.min((int) (progress * CRACK_STAGES), CRACK_STAGES - 1);
        if (stage != crackShown) {
            level.destroyBlockProgress(pet.getId(), foot, stage);
            crackShown = stage;
        }
    }

    /** @return the speed of the tool in the pet's hand on the block, as a player's is: Efficiency and Haste included */
    private static float destroySpeedOf(AbstractPet pet, ItemStack tool, BlockState state) {
        float speed = tool.getDestroySpeed(state);
        if (speed > 1.0F) {
            int efficiency = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BLOCK_EFFICIENCY, tool);
            if (efficiency > 0 && !tool.isEmpty()) {
                speed += efficiency * efficiency + 1;
            }
        }
        if (MobEffectUtil.hasDigSpeed(pet)) {
            speed *= 1.0F + (MobEffectUtil.getDigSpeedAmplification(pet) + 1) * 0.2F;
        }
        return speed;
    }

    private static float hardnessOf(ServerLevel level, BlockState state, BlockPos pos) {
        float hardness = state.getDestroySpeed(level, pos);
        return hardness > 0.0F ? hardness : DEFAULT_HARDNESS;
    }

    private static float divisorFor(ItemStack tool, BlockState state) {
        return state.requiresCorrectToolForDrops() && !tool.isCorrectToolForDrops(state) ? WRONG_TOOL_DIVISOR
            : RIGHT_TOOL_DIVISOR;
    }
}
