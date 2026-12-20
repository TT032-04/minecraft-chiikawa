package com.dwinovo.chiikawa.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dwinovo.chiikawa.entity.anim.PetJobRole;
import com.dwinovo.chiikawa.entity.brain.errand.ErrandCategory;
import com.dwinovo.chiikawa.entity.job.JobIds;
import com.dwinovo.chiikawa.entity.job.JobWork;
import com.dwinovo.chiikawa.init.InitRegistry;
import com.dwinovo.chiikawa.init.InitTag;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * That a job is in every place a job has to be, so that one added in some and forgotten in the rest fails here, naming the
 * job, and not in the game as a pet that does nothing. What adding one takes is written in the {@code entity.job} package's
 * documentation.
 */
class JobRosterTest {
    /** The number each job has in {@code InitRegistry}: constants, which the compiler writes in, so that nothing is registered. */
    private static final Map<ResourceLocation, Integer> NUMBERS = Map.of(
        JobIds.FARMER, InitRegistry.FARMER_ID,
        JobIds.FENCER, InitRegistry.FENCER_ID,
        JobIds.ARCHER, InitRegistry.ARCHER_ID,
        JobIds.MUSICIAN, InitRegistry.MUSICIAN_ID,
        JobIds.LANCER, InitRegistry.LANCER_ID,
        JobIds.LUMBERJACK, InitRegistry.LUMBERJACK_ID);

    /** @return every job there is, as {@link JobIds} lists them: all of its names but the one of a pet with no job */
    private static Set<ResourceLocation> jobs() throws IllegalAccessException {
        Set<ResourceLocation> jobs = new TreeSet<>();
        for (Field field : JobIds.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.getType() == ResourceLocation.class) {
                ResourceLocation id = (ResourceLocation) field.get(null);
                if (!id.equals(JobIds.NONE)) {
                    jobs.add(id);
                }
            }
        }
        return jobs;
    }

    @Test
    void everyJobHasANumberHereSoThatANewOneHasToBeAddedHere() throws IllegalAccessException {
        assertEquals(jobs(), new TreeSet<>(NUMBERS.keySet()),
            "a job is in JobIds and not in the numbers of this test, or the other way round");
    }

    @Test
    void theNumbersAreDistinctAndNoneIsThatOfAPetWithNoJob() {
        assertEquals(NUMBERS.size(), new HashSet<>(NUMBERS.values()).size(), "two jobs share a number");
        NUMBERS.forEach((job, number) -> assertTrue(number > InitRegistry.NONE_ID, job + " has the number of no job"));
    }

    @Test
    void theAnimationLayerKnowsEachJobByItsNumberAndName() {
        NUMBERS.forEach((job, number) -> assertEquals(job.getPath().toUpperCase(Locale.ROOT), PetJobRole.fromId(number).name(),
            job + " is a different role to the animation layer"));
        assertEquals(PetJobRole.NONE, PetJobRole.fromId(InitRegistry.NONE_ID));
        assertEquals(NUMBERS.size() + 1, PetJobRole.values().length, "a role with no job, or a job with no role");
    }

    @Test
    void everyJobHasAToolTag() throws IllegalAccessException {
        for (ResourceLocation job : jobs()) {
            String name = "ENTITY_" + job.getPath().toUpperCase(Locale.ROOT) + "_TOOLS";
            try {
                Field field = InitTag.class.getField(name);
                assertTrue(Modifier.isStatic(field.getModifiers()), name + " is not a constant");
            } catch (NoSuchFieldException e) {
                throw new AssertionError(job + " has no tool tag, InitTag." + name, e);
            }
        }
    }

    @Test
    void everyJobHasWorkInTheJobData() throws IllegalAccessException {
        assertEquals(jobs(), new TreeSet<>(JobWorkData.all().keySet()), "a job and the work of jobs are not the same set");
    }

    @Test
    void theWorkOfAJobIsDefinedAndListedOnce() {
        Set<ResourceLocation> defined = WorkData.all().keySet();
        JobWorkData.all().forEach((job, work) -> {
            assertFalse(work.work().isEmpty(), job + " has no work");
            assertEquals(work.work().size(), new HashSet<>(work.work()).size(), job + " lists an errand twice");
            work.work().forEach(errand -> assertTrue(defined.contains(errand), job + " names " + errand + ", which is no work"));
        });
    }

    @Test
    void aJobWhoseWorkIsDoneToBlocksSaysHowFarItLooks() {
        JobWorkData.all().forEach((job, work) -> {
            boolean toBlocks = work.work().stream().map(WorkData.all()::get).anyMatch(found -> found.target().filter(
                target -> target instanceof com.dwinovo.chiikawa.entity.brain.errand.work.WorkTarget.BlockTarget).isPresent());
            assertEquals(toBlocks, work.sight().isPresent(), job + (toBlocks ? " looks for blocks without a sight" : " has a sight with no blocks"));
        });
    }

    @Test
    void theEveningsLullGoesToTheWorkOfEveryJob() {
        for (JobWork work : JobWorkData.all().values()) {
            assertTrue(PersonalityData.WORK.containsAll(work.work()), "work left out of the evening: " + work.work());
        }
    }

    @Test
    void everyCombatErrandOfTheJobsIsWeighedAsFighting() {
        Map<ResourceLocation, ?> works = WorkData.all();
        Set<ResourceLocation> combat = new TreeSet<>();
        JobWorkData.all().values().forEach(job -> job.work().stream()
            .filter(errand -> WorkData.all().get(errand).category() == ErrandCategory.COMBAT).forEach(combat::add));
        assertEquals(combat, new TreeSet<>(PersonalityData.FIGHTING));
        assertTrue(PersonalityData.FIGHTING.containsAll(List.of(WorkData.MELEE, WorkData.HUNT_MELEE, WorkData.RANGED,
            WorkData.HUNT_RANGED, WorkData.THROW, WorkData.HUNT_THROW)), "the lancer's fighting is left out");
        assertFalse(PersonalityData.FIGHTING.contains(WorkData.FELL));
        assertFalse(PersonalityData.FIGHTING.contains(WorkData.PLAY_MUSIC));
        assertTrue(works.keySet().containsAll(PersonalityData.FIGHTING));
    }

    @Test
    void theLumberjackAndTheLancerAreInTheEveningsWork() {
        assertTrue(PersonalityData.WORK.contains(WorkData.FELL), "felling is left out of the evening");
        assertTrue(PersonalityData.WORK.contains(WorkData.THROW), "throwing is left out of the evening");
        assertTrue(PersonalityData.WORK.contains(WorkData.HUNT_THROW), "hunting with a trident is left out of the evening");
    }
}
