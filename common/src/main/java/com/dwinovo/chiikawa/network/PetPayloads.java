package com.dwinovo.chiikawa.network;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.entity.PetDirective;
import com.dwinovo.chiikawa.entity.PetRules;
import com.dwinovo.chiikawa.entity.brain.PetMind;
import com.dwinovo.chiikawa.entity.brain.errand.LackKey;
import com.dwinovo.chiikawa.entity.brain.errand.decide.DecisionTrace;
import com.dwinovo.chiikawa.entity.brain.errand.decide.WhyNot;
import com.dwinovo.chiikawa.entity.brain.errand.run.Running;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** What an owner asks of a pet from its screen, and what the players who can see a pet are told it does. */
public final class PetPayloads {
    public static final ResourceLocation PET_DIRECTIVE = new ResourceLocation(Constants.MOD_ID, "pet_directive");
    public static final ResourceLocation PET_RULES = new ResourceLocation(Constants.MOD_ID, "pet_rules");
    public static final ResourceLocation PET_GESTURE = new ResourceLocation(Constants.MOD_ID, "pet_gesture");
    public static final ResourceLocation PET_OUTLOOK = new ResourceLocation(Constants.MOD_ID, "pet_outlook");
    public static final ResourceLocation PET_NAME_PROMPT = new ResourceLocation(Constants.MOD_ID, "pet_name_prompt");
    public static final ResourceLocation PET_NAME = new ResourceLocation(Constants.MOD_ID, "pet_name");
    /** The most characters a name sent for a pet may have on the wire; a name of the usual length is a good deal shorter. */
    private static final int NAME_WIRE_MAX = 64;

    private PetPayloads() {
    }

    /**
     * Asks the player who has just tamed a pet to name it: opens the naming screen on their game.
     *
     * @param pet the pet's entity id
     */
    public record PetNamePromptPayload(int pet) implements MusicPayloads.Payload {
        public static PetNamePromptPayload read(FriendlyByteBuf buffer) {
            return new PetNamePromptPayload(buffer.readVarInt());
        }

        @Override
        public ResourceLocation id() {
            return PET_NAME_PROMPT;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
        }
    }

    /**
     * A name typed for a pet. Not trusted: the server checks that the pet is the sender's and within reach, and trims and
     * limits the name itself.
     *
     * @param pet the pet's entity id
     * @param name what was typed
     */
    public record PetNamePayload(int pet, String name) implements MusicPayloads.Payload {
        public static PetNamePayload read(FriendlyByteBuf buffer) {
            return new PetNamePayload(buffer.readVarInt(), buffer.readUtf(NAME_WIRE_MAX));
        }

        @Override
        public ResourceLocation id() {
            return PET_NAME;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
            buffer.writeUtf(name, NAME_WIRE_MAX);
        }
    }

    /**
     * An order picked on the pet screen: follow, sit, or get on with things.
     *
     * @param pet the pet's entity id; the server checks it is the sender's and within reach
     * @param directive the order
     */
    public record PetDirectivePayload(int pet, PetDirective directive) implements MusicPayloads.Payload {
        public static PetDirectivePayload read(FriendlyByteBuf buffer) {
            return new PetDirectivePayload(buffer.readVarInt(), PetDirective.fromId(buffer.readByte()));
        }

        @Override
        public ResourceLocation id() {
            return PET_DIRECTIVE;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
            buffer.writeByte(directive.ordinal());
        }
    }

    /**
     * What an owner has picked on the pet screen that the pet may and may not do.
     *
     * @param pet the pet's entity id; the server checks it is the sender's and within reach
     * @param rules all of them, as the screen now shows them
     */
    public record PetRulesPayload(int pet, PetRules rules) implements MusicPayloads.Payload {
        public static PetRulesPayload read(FriendlyByteBuf buffer) {
            return new PetRulesPayload(buffer.readVarInt(), PetRules.read(buffer));
        }

        @Override
        public ResourceLocation id() {
            return PET_RULES;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
            rules.write(buffer);
        }
    }

    /**
     * A pet made a move once, one named by data rather than by code — a clap as it listens
     * to music, say. A player's game plays it if the pet has an animation by that name, and
     * otherwise shows nothing.
     *
     * @param pet the pet's entity id
     * @param animation the move's animation name
     */
    public record PetGesturePayload(int pet, String animation) implements MusicPayloads.Payload {
        public static PetGesturePayload read(FriendlyByteBuf buffer) {
            return new PetGesturePayload(buffer.readVarInt(), buffer.readUtf());
        }

        @Override
        public ResourceLocation id() {
            return PET_GESTURE;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
            buffer.writeUtf(animation);
        }
    }

    /**
     * What a pet would do next and why it is not at work, for the screen of the owner who has its backpack open: sent now and
     * then while it is open, from what the pet's mind would decide and what it found when it last did. Each player's game
     * puts the keys into their language.
     *
     * @param pet the pet's entity id
     * @param next the errand it would start if it were on none, other than the one it is on
     * @param whyNotKey the translation key of why it is not at work, when it is not
     * @param lackKey the translation key of what it is short of, when that is why
     * @param lackIcon an item to picture what it is short of by, when that is why and there is one
     */
    public record PetOutlookPayload(int pet, Optional<ResourceLocation> next, Optional<String> whyNotKey,
                                    Optional<String> lackKey, Optional<ResourceLocation> lackIcon)
            implements MusicPayloads.Payload {
        public static PetOutlookPayload read(FriendlyByteBuf buffer) {
            return new PetOutlookPayload(buffer.readVarInt(), buffer.readOptional(FriendlyByteBuf::readResourceLocation),
                buffer.readOptional(FriendlyByteBuf::readUtf), buffer.readOptional(FriendlyByteBuf::readUtf),
                buffer.readOptional(FriendlyByteBuf::readResourceLocation));
        }

        /**
         * @param pet the pet's entity id
         * @param look how each errand would fare for the pet now, see {@code PetMind#look}, and the errand it is on
         * @param whyNot why the pet is not at work, if it is not
         * @return what the pet's screen is told
         */
        public static PetOutlookPayload of(int pet, PetMind.Look look, Optional<WhyNot> whyNot) {
            Optional<ResourceLocation> running = look.running().map(Running::errand);
            Optional<ResourceLocation> next = look.trace().lines().stream()
                .filter(line -> line.verdict().equals(DecisionTrace.STARTABLE) && !Optional.of(line.errand()).equals(running))
                .max(Comparator.comparingInt(DecisionTrace.Line::priority)
                    .thenComparing(line -> line.score().orElse(0.0F)))
                .map(DecisionTrace.Line::errand);
            return new PetOutlookPayload(pet, next, whyNot.map(WhyNot::reasonKey),
                whyNot.flatMap(WhyNot::lack).map(LackKey::translationKey),
                whyNot.flatMap(WhyNot::lack).flatMap(LackKey::icon));
        }

        @Override
        public ResourceLocation id() {
            return PET_OUTLOOK;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(pet);
            buffer.writeOptional(next, FriendlyByteBuf::writeResourceLocation);
            buffer.writeOptional(whyNotKey, FriendlyByteBuf::writeUtf);
            buffer.writeOptional(lackKey, FriendlyByteBuf::writeUtf);
            buffer.writeOptional(lackIcon, FriendlyByteBuf::writeResourceLocation);
        }
    }
}
