package com.dwinovo.chiikawa.network;

import com.dwinovo.chiikawa.Constants;
import com.dwinovo.chiikawa.task.TaskDifficulty;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

/** What a player sees on a labor board, sent when they open one. */
public final class BoardPayloads {
    public static final ResourceLocation BOARD_SLIPS = new ResourceLocation(Constants.MOD_ID, "board_slips");
    public static final ResourceLocation BOARD_UPGRADE = new ResourceLocation(Constants.MOD_ID, "board_upgrade");
    public static final ResourceLocation BOARD_FILTER = new ResourceLocation(Constants.MOD_ID, "board_filter");
    public static final ResourceLocation BOARD_ASSIGN = new ResourceLocation(Constants.MOD_ID, "board_assign");

    private BoardPayloads() {
    }

    /**
     * One slip on the board.
     *
     * @param type the slip type, named in the screen
     * @param icon the item the slip is pictured as
     * @param capability the job it is for
     * @param target how much work it asks for
     * @param taker who took it; empty while it is still up
     * @param difficulty how hard it is, named on its row
     */
    public record SlipView(ResourceLocation type, ResourceLocation icon, ResourceLocation capability,
                           int target, String taker, TaskDifficulty difficulty) {
        public static SlipView read(FriendlyByteBuf buffer) {
            return new SlipView(
                buffer.readResourceLocation(),
                buffer.readResourceLocation(),
                buffer.readResourceLocation(),
                buffer.readVarInt(),
                buffer.readUtf(),
                TaskDifficulty.byOrdinal(buffer.readVarInt())
            );
        }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeResourceLocation(type);
            buffer.writeResourceLocation(icon);
            buffer.writeResourceLocation(capability);
            buffer.writeVarInt(target);
            buffer.writeUtf(taker);
            buffer.writeVarInt(difficulty.ordinal());
        }
    }

    /**
     * A pet as the board's screen lists it.
     *
     * @param id the pet's UUID, which the screen sends back to name it or take it off
     * @param name what it is called
     */
    public record PetEntry(UUID id, String name) {
        public static PetEntry read(FriendlyByteBuf buffer) {
            return new PetEntry(buffer.readUUID(), buffer.readUtf());
        }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(id);
            buffer.writeUtf(name);
        }
    }

    /**
     * The next level of a board, as its screen offers it. The levels are server data, so the
     * screen is told rather than working it out.
     *
     * @param price what it costs, or 0 when there is none left to buy
     * @param daily how many slips a day it puts up
     * @param unlocks the kinds of work a board first puts up at it
     */
    public record NextLevel(int price, int daily, List<ResourceLocation> unlocks) {
        /** A board at the top: nothing left to buy. */
        public static final NextLevel NONE = new NextLevel(0, 0, List.of());

        public static NextLevel read(FriendlyByteBuf buffer) {
            return new NextLevel(buffer.readVarInt(), buffer.readVarInt(),
                buffer.readList(FriendlyByteBuf::readResourceLocation));
        }

        public void write(FriendlyByteBuf buffer) {
            buffer.writeVarInt(price);
            buffer.writeVarInt(daily);
            buffer.writeCollection(unlocks, FriendlyByteBuf::writeResourceLocation);
        }
    }

    /**
     * Opens the labor board screen with the day's slips, and sends it again after an
     * upgrade so the screen shows what was just paid for.
     *
     * @param board which board; the screen sends it back when the owner buys a level
     * @param level how far the board has been paid up
     * @param daily how many slips a day it puts up at that level
     * @param next what the level after it costs and gives
     * @param filter the one job the board puts slips up for, or empty when it puts up every job's in turn
     * @param filters the jobs the filter can be set to at this level, in the order the screen lists them
     * @param assigned the pets the board is set aside for, none while it is open to any
     * @param nearby the viewer's own pets near the board that could be named, which the screen offers
     */
    public record BoardSlipsPayload(BlockPos board, int level, int daily, NextLevel next, List<SlipView> slips,
                                    Optional<ResourceLocation> filter, List<ResourceLocation> filters,
                                    List<PetEntry> assigned, List<PetEntry> nearby)
            implements MusicPayloads.Payload {
        public static BoardSlipsPayload read(FriendlyByteBuf buffer) {
            return new BoardSlipsPayload(buffer.readBlockPos(), buffer.readVarInt(), buffer.readVarInt(),
                NextLevel.read(buffer), buffer.readList(SlipView::read),
                buffer.readOptional(FriendlyByteBuf::readResourceLocation),
                buffer.readList(FriendlyByteBuf::readResourceLocation),
                buffer.readList(PetEntry::read), buffer.readList(PetEntry::read));
        }

        @Override
        public ResourceLocation id() {
            return BOARD_SLIPS;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(board);
            buffer.writeVarInt(level);
            buffer.writeVarInt(daily);
            next.write(buffer);
            buffer.writeCollection(slips, (buf, slip) -> slip.write(buf));
            buffer.writeOptional(filter, FriendlyByteBuf::writeResourceLocation);
            buffer.writeCollection(filters, FriendlyByteBuf::writeResourceLocation);
            buffer.writeCollection(assigned, (buf, pet) -> pet.write(buf));
            buffer.writeCollection(nearby, (buf, pet) -> pet.write(buf));
        }
    }

    /**
     * A level bought for a board. The price is not in here: what a level costs is the
     * server's business, and a screen only asks for the next one.
     *
     * @param board which board; the server checks the player is still standing at it
     */
    public record BoardUpgradePayload(BlockPos board) implements MusicPayloads.Payload {
        public static BoardUpgradePayload read(FriendlyByteBuf buffer) {
            return new BoardUpgradePayload(buffer.readBlockPos());
        }

        @Override
        public ResourceLocation id() {
            return BOARD_UPGRADE;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(board);
        }
    }

    /**
     * A board set to put up one job's slips, or to put up every job's again. Like a level, what it
     * asks is not trusted: the server checks the player is at the board and the job is one the
     * board has slips for.
     *
     * @param board which board; the server checks the player is still standing at it
     * @param job the job to put slips up for, or empty for every job in turn
     */
    public record BoardFilterPayload(BlockPos board, Optional<ResourceLocation> job) implements MusicPayloads.Payload {
        public static BoardFilterPayload read(FriendlyByteBuf buffer) {
            return new BoardFilterPayload(buffer.readBlockPos(), buffer.readOptional(FriendlyByteBuf::readResourceLocation));
        }

        @Override
        public ResourceLocation id() {
            return BOARD_FILTER;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(board);
            buffer.writeOptional(job, FriendlyByteBuf::writeResourceLocation);
        }
    }

    /**
     * A pet named for a board, or taken off it. What it asks is not trusted: the server checks the player is at the board and,
     * to name a pet, that the pet is theirs and near.
     *
     * @param board which board; the server checks the player is still standing at it
     * @param pet the pet
     * @param add whether to name it, or to take it off
     */
    public record BoardAssignPayload(BlockPos board, UUID pet, boolean add) implements MusicPayloads.Payload {
        public static BoardAssignPayload read(FriendlyByteBuf buffer) {
            return new BoardAssignPayload(buffer.readBlockPos(), buffer.readUUID(), buffer.readBoolean());
        }

        @Override
        public ResourceLocation id() {
            return BOARD_ASSIGN;
        }

        @Override
        public void write(FriendlyByteBuf buffer) {
            buffer.writeBlockPos(board);
            buffer.writeUUID(pet);
            buffer.writeBoolean(add);
        }
    }
}
