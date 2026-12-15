package com.dwinovo.chiikawa.entity.brain.errand.step;

import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.entity.anim.PetAction;
import com.dwinovo.chiikawa.entity.brain.errand.run.Handle;
import com.dwinovo.chiikawa.entity.brain.errand.run.Step;
import com.dwinovo.chiikawa.entity.brain.errand.run.StepStatus;
import com.dwinovo.chiikawa.init.InitTag;
import com.dwinovo.chiikawa.utils.Shores;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Fishes from a shore: the pet stands in the block it was sent to, faces the water, and fishes by the clock instead of
 * throwing a bobber a player would watch. It casts, and then waits out a timer; each time the timer runs down the pet
 * has {@link #CATCH_CHANCE} of a bite, which it reels in a moment later into a catch from the game's own fishing loot,
 * as a player's line would bring in (fish, now and then junk or treasure, better with Luck of the Sea). A timer that
 * runs down without a bite is a miss. Catch or miss, the line is then taken in, with a pause of {@link #RETRIEVE_PAUSE}
 * ticks in which nothing of it is left on the water, and cast out again. A catch goes into the pet's bag, what does not fit pops out at its feet, and the
 * rod wears by one for each. Every catch is counted towards the slip the pet carries, if the work has one.
 *
 * <p>How long a wait is depends on the rod: {@link #intervalTicks} gets shorter with Lure. The fishing is a session:
 * it is done after {@link #CATCHES_PER_SESSION} catches, or {@link #LONGEST_SESSION} ticks, or when the bag has no room
 * for a fish, so that the pet does not fish for as long as the errand lasts and the errands that wait for it, such as
 * putting the catch away, are let through. It gives up if the spot is not one after all, or the pet has been moved off
 * it, or the rod is gone from its hand. Nothing it does is left half done: a pet cut off while it waits has lost only
 * the wait.
 *
 * <p>The line is seen: on a cast the pet throws a bobber to the water, which {@link AbstractPet#castBobber} syncs to
 * every client that draws it with the line from the rod, and it dips when there is a bite. The bobber is a few synced
 * values on the pet, not an entity, so nothing is left floating if the server forgets it: the step takes it in when it
 * ends however it ends ({@link #release}), and the pet takes in any bobber the fishing has stopped holding out.
 */
public final class Fishing implements Step {
    /** The most ticks a session lasts, which the errand's time is made to have room for beside the walk to the shore. */
    public static final int LONGEST_SESSION = 2400;
    /** How many catches end a session, so the pet is not at the water for ever and its errand is weighed again. */
    public static final int CATCHES_PER_SESSION = 6;
    /** How likely a bite is each time the timer runs down: a pet's line comes in empty more often than not. */
    public static final float CATCH_CHANCE = 0.35F;
    /** How many ticks the line is in, after a catch or a miss, before the pet casts it out again: most of a second. */
    static final int RETRIEVE_PAUSE = 16;
    /** How long a timer is, with a rod that has no Lure: five seconds. */
    static final int BASE_INTERVAL = 100;
    /** How much shorter a timer is for each level of Lure: a second. */
    static final int LURE_STEP = 20;
    /** The shortest a timer is, however good the rod. */
    static final int MIN_INTERVAL = 20;
    /** The most experience a catch is worth, as a player's is: one to six. */
    private static final int MAX_CATCH_EXPERIENCE = 6;
    /** How much wear a point of experience repairs on a rod with Mending. */
    private static final int MENDING_PER_EXPERIENCE = 2;
    /** How many ticks a bite is seen before the pet reels it in. */
    private static final int BITE_TICKS = 12;
    /** How many ticks there are between looks at whether the spot is still one, which reads many blocks. */
    private static final int LOOK_EVERY = 20;
    /** How far from its spot, squared, the pet may be and still be fishing from it: two blocks and a half. */
    private static final double TOO_FAR_SQR = 6.25;
    /** How long the first wait is, so that a pet that has just cast is seen to catch something soon: two seconds. */
    private static final int FIRST_WAIT = 40;
    /** How many ticks there are between the ripples of a line that waits, which show it is out. */
    private static final int RIPPLE_EVERY = 20;

    private final BlockPos spot;
    private final Optional<ResourceLocation> workCounter;
    private final int toolWear;

    private Direction side = Direction.NORTH;
    private int ticks;
    /** Ticks until the timer runs down. */
    private int wait;
    /** Ticks until a bite is reeled in; none while there is no bite. */
    private int bite;
    /** Ticks until the line is cast again after it was taken in; none while it is out or at the start. */
    private int pause;
    private int catches;

    /**
     * @param spot the shore, the block the pet stands in
     * @param workCounter the work each catch reports, if the work has one
     * @param toolWear how much the rod wears for each catch, none for none
     */
    public Fishing(BlockPos spot, Optional<ResourceLocation> workCounter, int toolWear) {
        this.spot = spot;
        this.workCounter = workCounter;
        this.toolWear = toolWear;
    }

    /**
     * @param lure the level of Lure on the rod, none for none
     * @return how long the timer is, in ticks, before it varies: five seconds, a second less for each level, and never less
     *         than {@link #MIN_INTERVAL}
     */
    public static int intervalTicks(int lure) {
        return Math.max(MIN_INTERVAL, BASE_INTERVAL - LURE_STEP * Math.max(lure, 0));
    }

    /**
     * @param lure the level of Lure on the rod, none for none
     * @return how many ticks a catch takes on average: the timer over the chance of a bite, the few ticks of a bite not
     *         counted
     */
    public static float averageTicksPerCatch(int lure) {
        return intervalTicks(lure) / CATCH_CHANCE;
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
        ItemStack rod = pet.getMainHandItem();
        if (!rod.is(InitTag.ENTITY_FISHER_TOOLS)) {
            return StepStatus.gaveUp("no_rod");
        }
        if (pet.distanceToSqr(Vec3.atBottomCenterOf(spot)) > TOO_FAR_SQR) {
            return StepStatus.gaveUp("too_far");
        }
        if (ticks % LOOK_EVERY == 0) {
            Optional<Direction> water = Shores.waterSide(level, spot);
            if (water.isEmpty()) {
                return StepStatus.gaveUp("gone");
            }
            side = water.get();
        }
        if (catches >= CATCHES_PER_SESSION || ticks >= LONGEST_SESSION || bagIsFull(pet)) {
            return StepStatus.DONE;
        }
        Vec3 line = Shores.castPoint(level, spot, side);
        handle.lookAt(line);
        if (ticks == 0) {
            cast(handle, level, pet, line);
            wait = FIRST_WAIT;
        }
        ticks++;
        if (pause > 0) {
            // The line is in. Whatever came of it is over and nothing of it is left on the water; then the next cast.
            pause--;
            if (pause == 0) {
                cast(handle, level, pet, line);
                wait = nextWait(pet, rod);
            }
            return StepStatus.RUNNING;
        }
        if (bite > 0) {
            bite--;
            if (bite == 0) {
                reel(handle, level, pet, rod, line);
            } else {
                pet.holdBobber(true);
            }
            return StepStatus.RUNNING;
        }
        pet.holdBobber(false);
        wait--;
        if (wait > 0) {
            if (ticks % RIPPLE_EVERY == 0) {
                level.sendParticles(ParticleTypes.FISHING, line.x, line.y, line.z, 1, 0.05, 0.0, 0.05, 0.0);
            }
            return StepStatus.RUNNING;
        }
        // The timer has run down.
        if (pet.getRandom().nextFloat() < CATCH_CHANCE) {
            bite = BITE_TICKS;
            sight(level, line, true);
        } else {
            // A miss: the line is taken in with nothing on it, and cast again.
            sight(level, line, false);
            retrieve(handle, level, pet, line, false);
        }
        return StepStatus.RUNNING;
    }

    /** @return how long to wait for the next timer: the rod's interval, a fifth more or less */
    private static int nextWait(AbstractPet pet, ItemStack rod) {
        int interval = intervalTicks(EnchantmentHelper.getFishingSpeedBonus(rod));
        return interval + Mth.nextInt(pet.getRandom(), -interval / 5, interval / 5);
    }

    /** @return whether the bag has no room for another fish, the one thing a session is sure to bring in */
    private static boolean bagIsFull(AbstractPet pet) {
        return pet.pockets().roomFor(new ItemStack(Items.COD)) <= 0;
    }

    /** The cast: a swing of the rod, the sound a bobber makes thrown, and a splash where the line falls. */
    private void cast(Handle handle, ServerLevel level, AbstractPet pet, Vec3 line) {
        // Body and head turn to the water the line falls in, so that the rod points out over it and not along the bank.
        handle.faceYaw((float) (Mth.atan2(line.z - pet.getZ(), line.x - pet.getX()) * 57.29578F) - 90.0F);
        handle.action(PetAction.HARVEST);
        handle.swing();
        pet.castBobber(line);
        level.playSound(null, spot, SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5F,
            0.4F / (pet.getRandom().nextFloat() * 0.4F + 0.8F));
        level.sendParticles(ParticleTypes.SPLASH, line.x, line.y, line.z, 6, 0.2, 0.0, 0.2, 0.02);
    }

    /** What is seen of the line when its timer runs down: a stir and a splash for a bite, a few ripples for none. */
    private void sight(ServerLevel level, Vec3 line, boolean biting) {
        if (biting) {
            level.playSound(null, spot, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.25F, 1.0F);
            level.sendParticles(ParticleTypes.FISHING, line.x, line.y, line.z, 8, 0.25, 0.0, 0.25, 0.02);
            level.sendParticles(ParticleTypes.BUBBLE, line.x, line.y - 0.2, line.z, 4, 0.2, 0.1, 0.2, 0.02);
        } else {
            // A miss: the fish nosed the bait and left, a faint plink and a few ripples, nothing to reel in.
            level.playSound(null, spot, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.08F, 1.6F);
            level.sendParticles(ParticleTypes.FISHING, line.x, line.y, line.z, 2, 0.15, 0.0, 0.15, 0.01);
        }
    }

    /** The bite is reeled in: a catch into the bag, the rod worn, the catch counted, and the line out again. */
    private void reel(Handle handle, ServerLevel level, AbstractPet pet, ItemStack rod, Vec3 line) {
        retrieve(handle, level, pet, line, true);
        level.sendParticles(ParticleTypes.SPLASH, line.x, line.y, line.z, 12, 0.3, 0.1, 0.3, 0.1);
        for (ItemStack caught : catchOf(level, pet, rod, line)) {
            ItemStack left = pet.pockets().stow(caught);
            if (!left.isEmpty()) {
                Block.popResource(level, spot, left);
            }
        }
        if (toolWear > 0) {
            // 1.20.1 uses the old Consumer-callback hurtAndBreak signature.
            rod.hurtAndBreak(toolWear, pet, worn -> worn.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }
        mend(pet, rod);
        catches++;
        workCounter.ifPresent(counter -> handle.reportWork(counter, 1));
    }

    /**
     * Takes the line in, after a catch or a miss: a pull of the rod, the bobber gone from the water and the rod drawn
     * with its bobber again, and a short pause before the next cast so that the one does not run into the other.
     *
     * @param caught whether there is a catch on the line, which the pull is a hard one for
     */
    private void retrieve(Handle handle, ServerLevel level, AbstractPet pet, Vec3 line, boolean caught) {
        handle.action(PetAction.HARVEST);
        handle.swing();
        level.playSound(null, spot, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, caught ? 1.0F : 0.4F,
            0.4F / (pet.getRandom().nextFloat() * 0.4F + 0.8F));
        pet.reelInBobber();
        bite = 0;
        pause = RETRIEVE_PAUSE;
    }

    /**
     * Mending: a player's catch brings experience, one to six points, that a rod with Mending is repaired by, two points
     * of wear for each. A pet picks nothing up off the water, so the rod is repaired by what the catch is worth, as
     * the game repairs it. Nothing is done for a rod without Mending or one that is not worn.
     */
    private static void mend(AbstractPet pet, ItemStack rod) {
        if (rod.isEmpty() || !rod.isDamaged() || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, rod) <= 0) {
            return;
        }
        int experience = 1 + pet.getRandom().nextInt(MAX_CATCH_EXPERIENCE);
        rod.setDamageValue(Math.max(0, rod.getDamageValue() - experience * MENDING_PER_EXPERIENCE));
    }

    /**
     * @return what the game's own fishing loot gives for this rod where the line fell, as a player's line would bring in:
     *         the rod's Luck of the Sea, and the biome. The bobber is only there for the loot to ask whether the water is
     *         open, which a bobber that has not been thrown says it is
     */
    private static List<ItemStack> catchOf(ServerLevel level, AbstractPet pet, ItemStack rod, Vec3 line) {
        FishingHook bobber = EntityType.FISHING_BOBBER.create(level);
        LootParams params = new LootParams.Builder(level)
            .withParameter(LootContextParams.ORIGIN, line)
            .withParameter(LootContextParams.TOOL, rod)
            .withParameter(LootContextParams.THIS_ENTITY, bobber != null ? bobber : pet)
            .withParameter(LootContextParams.KILLER_ENTITY, pet)
            .withLuck(EnchantmentHelper.getFishingLuckBonus(rod))
            .create(LootContextParamSets.FISHING);
        LootTable table = level.getServer().getLootData().getLootTable(BuiltInLootTables.FISHING);
        return table.getRandomItems(params);
    }

    /** However the fishing ends, the line is taken in: the bobber is gone from the water and the rod is not drawn tied to it. */
    @Override
    public void release(Handle handle) {
        LiveHandle.of(handle).pet().reelInBobber();
    }

    @Override
    public boolean holdsGaze() {
        return true;
    }
}
