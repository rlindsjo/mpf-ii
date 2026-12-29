package net.tilialacus.mpf2.core;

import java.util.ArrayList;
import java.util.List;

/** What is on a tape, worked out from its blocks. */
public final class TapeContents {

    public enum Kind {
        /** Written by {@code SAVE T} or the monitor's {@code W}. */
        NAMED,
        /** Written by {@code SAVE A}. */
        APPLE_BASIC,
        /** Anything else, such as the monitor's {@code WA}. */
        DATA
    }

    /** One saved item. The name is empty if it has none. */
    public record Entry(Kind kind, String name, int bytes) {
    }

    /**
     * An entry and where it is: it starts at block number {@code block} of the
     * tape, and {@code address} is where a named item was saved from, or -1.
     */
    public record Place(Entry entry, int block, int address) {
    }

    // A record: name (6), last record number, record number, data.
    private static final int NAME_LENGTH = 6;
    private static final int NUMBER = 7;
    private static final int HEADER = 8;
    private static final int SHORTEST_RECORD = HEADER + 1; // the last part of a program
    private static final int APPLE_HEADER = 3;

    private TapeContents() {
    }

    public static List<Entry> of(List<byte[]> blocks) {
        return places(blocks).stream().map(Place::entry).toList();
    }

    public static List<Place> places(List<byte[]> blocks) {
        List<Place> places = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            byte[] block = blocks.get(i);
            if (isRecord(block)) {
                // Record 0 holds only the addresses; the others add to it.
                if (block[NUMBER] == 0) {
                    places.add(new Place(new Entry(Kind.NAMED, name(block), 0), i, address(block)));
                } else if (!places.isEmpty() && places.getLast().entry().kind() == Kind.NAMED) {
                    Place place = places.removeLast();
                    Entry entry = place.entry();
                    places.add(new Place(new Entry(Kind.NAMED, entry.name(), entry.bytes() + block.length - HEADER),
                            place.block(), place.address()));
                }
            } else if (i + 1 < blocks.size() && isAppleProgram(block, blocks.get(i + 1))) {
                places.add(new Place(new Entry(Kind.APPLE_BASIC, "", blocks.get(i + 1).length), i, -1));
                i++;
            } else {
                places.add(new Place(new Entry(Kind.DATA, "", block.length), i, -1));
            }
        }
        return places;
    }

    /** The first two bytes of record 0. */
    private static int address(byte[] record) {
        return record.length < HEADER + 2 ? -1 : (record[HEADER] & 0xFF) | (record[HEADER + 1] & 0xFF) << 8;
    }

    /** Names are stored in screen characters, which have the high bit set. */
    private static boolean isRecord(byte[] block) {
        if (block.length < SHORTEST_RECORD) {
            return false;
        }
        for (int i = 0; i < NAME_LENGTH; i++) {
            if (block[i] >= 0) {
                return false;
            }
        }
        return true;
    }

    /** A length, low byte first, and a flag, then a program one byte longer than that. */
    private static boolean isAppleProgram(byte[] header, byte[] program) {
        return header.length == APPLE_HEADER
                && program.length == ((header[0] & 0xFF) | (header[1] & 0xFF) << 8) + 1;
    }

    private static String name(byte[] record) {
        StringBuilder name = new StringBuilder();
        for (int i = 0; i < NAME_LENGTH; i++) {
            name.append((char) (record[i] & 0x7F));
        }
        return name.toString().strip();
    }
}
