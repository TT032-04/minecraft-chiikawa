package com.dwinovo.chiikawa.network;

import com.dwinovo.chiikawa.block.LaborBoardBlockEntity;
import com.dwinovo.chiikawa.entity.AbstractPet;
import com.dwinovo.chiikawa.init.InitBlockEntities;
import com.dwinovo.chiikawa.platform.Services;
import com.dwinovo.chiikawa.shop.Wallet;
import com.dwinovo.chiikawa.task.BoardLevels;
import com.dwinovo.chiikawa.task.PetTaskTypes;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;

/**
 * Levels bought for a labor board. The screen shows a price and the server charges it:
 * a screen is a picture of what the board was a moment ago, and the money leaves the
 * player's pockets here.
 */
public final class BoardServerPacketHandler {
    /** How far from a board an owner may stand and still buy it a level. */
    private static final double REACH_SQR = 64.0;
    /** How far from a board a pet may be and still be named for it: what the screen offers, and what the server accepts. */
    private static final double NEARBY_RANGE = 32.0;
    /** How many of the viewer's pets the screen offers to name. */
    private static final int MAX_OFFERED = 12;

    private BoardServerPacketHandler() {
    }

    /** @return the board as its screen shows it, with none of the viewer's pets to name */
    public static BoardPayloads.BoardSlipsPayload view(BlockPos pos, LaborBoardBlockEntity board) {
        return view(pos, board, null);
    }

    /**
     * @param viewer who opens the screen, whose own pets near the board it offers to name; none for no viewer
     * @return the board as its screen shows it
     */
    public static BoardPayloads.BoardSlipsPayload view(BlockPos pos, LaborBoardBlockEntity board, ServerPlayer viewer) {
        board.refreshNames();
        BoardLevels levels = BoardLevels.current();
        int level = board.boardLevel();
        int price = levels.priceAfter(level);
        BoardPayloads.NextLevel next = price > 0
            ? new BoardPayloads.NextLevel(price, levels.slipsAt(level + 1), firstPutUpAt(level + 1))
            : BoardPayloads.NextLevel.NONE;
        return new BoardPayloads.BoardSlipsPayload(pos, level, levels.slipsAt(level), next, board.slipViews(),
            board.filter(), board.filterOptions(), named(board), nearbyPets(pos, board, viewer));
    }

    private static List<BoardPayloads.PetEntry> named(LaborBoardBlockEntity board) {
        return board.roster().entries().stream()
            .map(entry -> new BoardPayloads.PetEntry(entry.id(), entry.name()))
            .toList();
    }

    /** The viewer's own pets near the board that the board does not name yet, the nearest first. */
    private static List<BoardPayloads.PetEntry> nearbyPets(BlockPos pos, LaborBoardBlockEntity board, ServerPlayer viewer) {
        if (viewer == null) {
            return List.of();
        }
        return viewer.serverLevel()
            .getEntitiesOfClass(AbstractPet.class, new AABB(pos).inflate(NEARBY_RANGE),
                pet -> pet.isOwnedBy(viewer) && !board.roster().has(pet.getUUID()))
            .stream()
            .sorted(Comparator.comparingDouble(pet -> pet.distanceToSqr(pos.getCenter())))
            .limit(MAX_OFFERED)
            .map(pet -> new BoardPayloads.PetEntry(pet.getUUID(), pet.getDisplayName().getString()))
            .toList();
    }

    /** The kinds of work a board first puts up at this level: what buying it adds besides slips. */
    private static List<ResourceLocation> firstPutUpAt(int level) {
        return PetTaskTypes.all().entrySet().stream()
            .filter(entry -> entry.getValue().minLevel() == level)
            .map(Map.Entry::getKey)
            .toList();
    }

    public static void handleUpgrade(BoardPayloads.BoardUpgradePayload payload, ServerPlayer player) {
        buyLevel(payload.board(), player);
        // Sold or not, the screen is sent back as the board now stands, so an owner who
        // could not pay sees why rather than clicking at a button that does nothing.
        player.level().getBlockEntity(payload.board(), InitBlockEntities.LABOR_BOARD.get())
            .ifPresent(board -> Services.NETWORK.sendToClient(player, view(payload.board(), board, player)));
    }

    public static void handleFilter(BoardPayloads.BoardFilterPayload payload, ServerPlayer player) {
        setFilter(payload.board(), payload.job(), player);
        // Whether it was set or not, the screen is sent back as the board now stands.
        player.level().getBlockEntity(payload.board(), InitBlockEntities.LABOR_BOARD.get())
            .ifPresent(board -> Services.NETWORK.sendToClient(player, view(payload.board(), board, player)));
    }

    public static void handleAssign(BoardPayloads.BoardAssignPayload payload, ServerPlayer player) {
        assign(payload.board(), payload.pet(), payload.add(), player);
        // Whether it was done or not, the screen is sent back as the board now stands.
        player.level().getBlockEntity(payload.board(), InitBlockEntities.LABOR_BOARD.get())
            .ifPresent(board -> Services.NETWORK.sendToClient(player, view(payload.board(), board, player)));
    }

    /**
     * Names a pet for a board, or takes it off, if the player is standing at it. Only a player's own pet, and one near the
     * board, can be named; any player at the board can take a pet off, as any can set its filter.
     *
     * @return whether the board's list changed
     */
    public static boolean assign(BlockPos pos, UUID pet, boolean add, ServerPlayer player) {
        if (player.distanceToSqr(pos.getCenter()) > REACH_SQR) {
            return false;
        }
        Optional<LaborBoardBlockEntity> found = player.level().getBlockEntity(pos, InitBlockEntities.LABOR_BOARD.get());
        if (found.isEmpty()) {
            return false;
        }
        if (!add) {
            return found.get().unassign(pet);
        }
        return player.serverLevel().getEntity(pet) instanceof AbstractPet named
            && named.isOwnedBy(player)
            && named.distanceToSqr(pos.getCenter()) <= NEARBY_RANGE * NEARBY_RANGE
            && found.get().assign(named);
    }

    /**
     * Sets a board to one job's slips, or back to every job's, if the player is standing at it.
     *
     * @return whether the board was set
     */
    public static boolean setFilter(BlockPos pos, Optional<ResourceLocation> job, ServerPlayer player) {
        if (player.distanceToSqr(pos.getCenter()) > REACH_SQR) {
            return false;
        }
        return player.level().getBlockEntity(pos, InitBlockEntities.LABOR_BOARD.get())
            .map(board -> board.setFilter(job))
            .orElse(false);
    }

    /**
     * Sells a board its next level, if the owner is standing at it and has the money.
     *
     * @return whether the board went up a level
     */
    public static boolean buyLevel(BlockPos pos, ServerPlayer player) {
        if (player.distanceToSqr(pos.getCenter()) > REACH_SQR) {
            return false;
        }
        Optional<LaborBoardBlockEntity> found = player.level()
            .getBlockEntity(pos, InitBlockEntities.LABOR_BOARD.get());
        if (found.isEmpty()) {
            return false;
        }
        LaborBoardBlockEntity board = found.get();
        int price = BoardLevels.current().priceAfter(board.boardLevel());
        // A board at its top level has nothing to sell, and a price is paid in full or not
        // at all: nobody leaves half the money on the counter for half a level.
        if (price <= 0 || !Wallet.pay(player.getInventory(), price)) {
            return false;
        }
        board.upgrade();
        player.level().playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.4F);
        player.containerMenu.broadcastChanges();
        return true;
    }
}
