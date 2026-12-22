package com.dwinovo.chiikawa.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The pets a labor board is set aside for. With none named a board is open to any pet of the right job, as it always was;
 * with some named, only they may use it. Which jobs' slips it puts up is the board's filter and is none of this.
 *
 * @param entries the named pets, at most {@link #MAX}, each once
 */
public record BoardRoster(List<Entry> entries) {
    /** How many pets a board can be set aside for. */
    public static final int MAX = 4;
    /** A board for anyone. */
    public static final BoardRoster EMPTY = new BoardRoster(List.of());

    /**
     * A named pet.
     *
     * @param id the pet's UUID
     * @param name what it was called when it was named, which is all a board that cannot see it has to show
     */
    public record Entry(UUID id, String name) {
    }

    public BoardRoster {
        List<Entry> kept = new ArrayList<>();
        for (Entry entry : entries) {
            if (kept.size() < MAX && kept.stream().noneMatch(have -> have.id().equals(entry.id()))) {
                kept.add(entry);
            }
        }
        entries = List.copyOf(kept);
    }

    /** @return whether any pet is named, which is what makes the board theirs */
    public boolean isDesignated() {
        return !entries.isEmpty();
    }

    /** @return whether this pet is one of the named */
    public boolean has(UUID pet) {
        return entries.stream().anyMatch(entry -> entry.id().equals(pet));
    }

    /** @return whether this pet may use the board: any may while none is named, and otherwise only the named */
    public boolean allows(UUID pet) {
        return entries.isEmpty() || has(pet);
    }

    public boolean isFull() {
        return entries.size() >= MAX;
    }

    /** @return the roster with this pet named, or empty when it is named already or there is no room */
    public Optional<BoardRoster> with(UUID pet, String name) {
        if (isFull() || has(pet)) {
            return Optional.empty();
        }
        List<Entry> next = new ArrayList<>(entries);
        next.add(new Entry(pet, name));
        return Optional.of(new BoardRoster(next));
    }

    /** @return the roster without this pet; the same one when it was not named */
    public BoardRoster without(UUID pet) {
        return new BoardRoster(entries.stream().filter(entry -> !entry.id().equals(pet)).toList());
    }
}
