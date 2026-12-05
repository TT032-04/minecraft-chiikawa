package com.dwinovo.chiikawa.data;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.brain.combat.Ground;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandCategory;
import com.dwinovo.chiikawa.entity.brain.errand.work.Work;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkActions;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkRequirement;
import com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget;
import com.dwinovo.chiikawa.init.InitTag;
import com.dwinovo.chiikawa.task.PetWorkCounters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;

/**
 * The generated works, by the id of the errand each is: what the pet does, what kind of errand it is, what it
 * counts for a slip and what it needs. Written beside the errand's settings, see {@link ErrandFiles}. The ids of
 * the works are for this generator and for tests: nothing in the game names a work, it has what its file says.
 */
public final class WorkData {
    /** Reaping the ripe crop. */
    public static final ResourceLocation HARVEST = id("harvest");
    /** Planting a seed in bare soil. */
    public static final ResourceLocation PLANT = id("plant");
    /** Putting the crop away in a container. */
    public static final ResourceLocation DELIVER = id("deliver");
    /** Felling a tree that grew by itself, whole, into the bag. */
    public static final ResourceLocation FELL = id("fell");
    /** Fishing from a shore, a catch at a time, into the bag. */
    public static final ResourceLocation FISH = id("fish");
    /** Pulling up a wild plant. */
    public static final ResourceLocation WEED = id("weed");
    /** Picking a mushroom. */
    public static final ResourceLocation PICK_MUSHROOM = id("pick_mushroom");
    /** Fighting with a sword what hurts the pet, what is about its owner and what comes by. */
    public static final ResourceLocation MELEE = id("melee");
    /** Fighting the same with a bow. */
    public static final ResourceLocation RANGED = id("ranged");
    /** Hunting the hostile things in the area with a sword, a little at a time, as a free pet does. */
    public static final ResourceLocation HUNT_MELEE = id("hunt_melee");
    /** Hunting them with a bow. */
    public static final ResourceLocation HUNT_RANGED = id("hunt_ranged");
    /** Fighting the same with a trident thrown at what is some way off. */
    public static final ResourceLocation THROW = id("throw");
    /** Hunting them with a thrown trident. */
    public static final ResourceLocation HUNT_THROW = id("hunt_throw");
    /** Playing the song on the held music box. */
    public static final ResourceLocation PLAY_MUSIC = id("play_music");
    /** One second of a performance, which a street performance slip counts. */
    public static final ResourceLocation PLAY_MUSIC_SECOND = id("play_music_second");
    /** One weed pulled up. */
    public static final ResourceLocation WEED_PULLED = id("weed");
    /** One mushroom picked. */
    public static final ResourceLocation MUSHROOM_PICKED = id("pick_mushroom");
    /** One log felled, which a logging slip counts. */
    public static final ResourceLocation LOG_FELLED = id("log");
    /** One catch reeled in, which a fishing slip counts. */
    public static final ResourceLocation FISH_CAUGHT = id("fish_caught");
    /** One ripe crop reaped, which a harvesting slip counts. */
    public static final ResourceLocation CROP_HARVESTED = id("harvest");

    private WorkData() {
    }

    /** @return works by errand id */
    public static Map<ResourceLocation, Work<?, ?>> all() {
        // A fight in defence names no counter: the slay is reported by the death hook, and one here would give it the slip
        // bonus at a priority that is already the highest a work has. A hunt names it, and has the bonus at its own.
        Optional<WorkTarget> guard = Optional.of(new WorkTarget.Foe("no_attack_target",
            Set.of(Ground.SELF, Ground.OWNER, Ground.NEARBY)));
        Optional<WorkTarget> hunt = Optional.of(new WorkTarget.Foe("no_attack_target", Set.of(Ground.HUNT)));
        Map<ResourceLocation, Work<?, ?>> works = new HashMap<>(Map.ofEntries(
            // Reaping names a counter so that a harvesting slip can count it. It asks for no slip: a farmer still
            // reaps what is ripe without one, and a slip only makes it the work the pet picks first.
            Map.entry(HARVEST, new Work<>(WorkActions.HARVEST_BLOCK, ErrandCategory.WORK, Optional.of(CROP_HARVESTED), List.of(),
                Optional.of(new WorkTarget.RipeCrop("no_crop")), Optional.empty())),
            // A lumberjack fells a tree of its own accord, as a farmer reaps a crop, and a logging slip counts the logs.
            // Only trees that grew by itself: see WorkTarget.Tree.
            Map.entry(FELL, new Work<>(WorkActions.FELL_TREE, ErrandCategory.WORK, Optional.of(LOG_FELLED), List.of(),
                Optional.of(new WorkTarget.Tree(BlockTags.LOGS, "no_tree")), Optional.empty())),
            // A fisher stands on a shore where the water is still and deep enough, and fishes by a timer: see
            // WorkTarget.Shore and Fishing.
            Map.entry(FISH, new Work<>(WorkActions.FISH, ErrandCategory.WORK, Optional.of(FISH_CAUGHT), List.of(),
                Optional.of(new WorkTarget.Shore("no_shore")), Optional.empty())),
            Map.entry(PLANT, new Work<>(WorkActions.PLANT_BLOCK, ErrandCategory.WORK, Optional.empty(), List.of(),
                Optional.of(new WorkTarget.PlantableSoil("no_farmland")), Optional.empty())),
            Map.entry(DELIVER, new Work<>(WorkActions.DEPOSIT, ErrandCategory.WORK, Optional.empty(), List.of(),
                Optional.of(new WorkTarget.Container(InitTag.ENTITY_DELEVER_CONTAINER, InitTag.ENTITY_DELIVER_ITEMS,
                    "no_container")), Optional.empty())),
            // A wild pet forages on its own; an owned one only on a slip that counts it, since on its own it would
            // strip the grass and mushrooms its owner keeps around the base.
            Map.entry(WEED, new Work<>(WorkActions.HARVEST_BLOCK, ErrandCategory.FORAGE, Optional.of(WEED_PULLED),
                List.of(WorkRequirement.WILD_OR_SLIP), Optional.of(new WorkTarget.Blocks(InitTag.ENTITY_WEEDS, "no_weed")),
                Optional.empty())),
            Map.entry(PICK_MUSHROOM, new Work<>(WorkActions.HARVEST_BLOCK, ErrandCategory.FORAGE, Optional.of(MUSHROOM_PICKED),
                List.of(WorkRequirement.WILD_OR_SLIP, WorkRequirement.AT_NIGHT),
                Optional.of(new WorkTarget.Blocks(InitTag.ENTITY_MUSHROOMS, "no_mushroom")), Optional.empty())),
            Map.entry(MELEE, new Work<>(WorkActions.STRIKE, ErrandCategory.COMBAT, Optional.empty(), List.of(), guard,
                Optional.empty())),
            Map.entry(RANGED, new Work<>(WorkActions.SHOOT, ErrandCategory.COMBAT, Optional.empty(), List.of(), guard,
                Optional.empty())),
            Map.entry(HUNT_MELEE, new Work<>(WorkActions.STRIKE, ErrandCategory.COMBAT, Optional.of(PetWorkCounters.SLAY),
                List.of(), hunt, Optional.empty())),
            Map.entry(HUNT_RANGED, new Work<>(WorkActions.SHOOT, ErrandCategory.COMBAT, Optional.of(PetWorkCounters.SLAY),
                List.of(), hunt, Optional.empty())),
            Map.entry(THROW, new Work<>(WorkActions.HURL, ErrandCategory.COMBAT, Optional.empty(), List.of(), guard,
                Optional.empty())),
            Map.entry(HUNT_THROW, new Work<>(WorkActions.HURL, ErrandCategory.COMBAT, Optional.of(PetWorkCounters.SLAY),
                List.of(), hunt, Optional.empty())),
            Map.entry(PLAY_MUSIC, new Work<>(WorkActions.BUSK, ErrandCategory.WORK, Optional.of(PLAY_MUSIC_SECOND), List.of(),
                Optional.empty(), Optional.empty()))));
        works.putAll(PastimeData.works());
        return works;
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation(Constants.MOD_ID, path);
    }
}
