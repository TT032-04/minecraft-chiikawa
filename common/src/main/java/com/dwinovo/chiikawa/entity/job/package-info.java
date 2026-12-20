/**
 * What a job is, and what adding one takes. A job is a number a pet carries, a tool in its bag that makes it, and the
 * errands its data names; none of it is looked up by the name of any one job, so a new job is a matter of adding it to
 * each of the places below, and the tests named beside them say which one was left out.
 *
 * <ol>
 *   <li><b>Its id</b>: {@link com.dwinovo.chiikawa.entity.job.JobIds} for the name, and in
 *       {@code InitRegistry} a {@code <NAME>_ID} number (the next one, never one reused) and the registered job, with
 *       its case in {@code getCapabilityFromId}. {@link com.dwinovo.chiikawa.entity.anim.PetJobRole} takes the number too,
 *       and the animation resolver's switch over it has to name the role, so that is checked by the compiler.</li>
 *   <li><b>Its tool</b>: an {@code InitTag.ENTITY_<NAME>_TOOLS} item tag, filled in {@code TagData}. Holding something of the
 *       tag in the first slot of the bag is what makes a pet the job, see
 *       {@link com.dwinovo.chiikawa.entity.job.impl.BasicJob#canAssume}. A tool that is also a weapon is told apart from a
 *       fencer's by the tag it is in, and what fighting with it is, is for {@code Arms}.</li>
 *   <li><b>Its work</b>: the errands it adds, in the order the pet weighs them, in {@code JobWorkData}, each defined in
 *       {@code WorkData} and given its priority and settings in {@code ErrandSettingsData}. A job whose work is done to
 *       blocks says how far it looks. {@code PersonalityData} needs nothing for it: the evening's lull is given to the work of
 *       every job in {@code JobWorkData}, and every combat errand of the work is weighed as fighting.</li>
 *   <li><b>Its slips</b>: a task type in {@code PetTaskTypeData}, if the labor board is to have work for it.</li>
 *   <li><b>Its cases</b>: a scenario in the game tests' {@code ErrandScenarios} for each errand it adds, and a line for the
 *       tool and for the work in {@code JobGameTests}.</li>
 * </ol>
 *
 * <p>{@code JobRosterTest} holds the first, third and the personality's part of this to what is written here, and fails
 * naming the job and the place when a job is in one and not in another.
 */
package com.dwinovo.chiikawa.entity.job;
