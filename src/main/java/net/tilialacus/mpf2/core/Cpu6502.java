package net.tilialacus.mpf2.core;

/**
 * NMOS 6502 with the documented instruction set. Instructions execute as a
 * whole and report how many clock cycles they took.
 */
public final class Cpu6502 {

    private static final int CARRY = 0x01;
    private static final int ZERO = 0x02;
    private static final int INTERRUPT = 0x04;
    private static final int DECIMAL = 0x08;
    private static final int BREAK = 0x10;
    private static final int UNUSED = 0x20;
    private static final int OVERFLOW = 0x40;
    private static final int NEGATIVE = 0x80;

    private static final int STACK = 0x0100;
    private static final int RESET_VECTOR = 0xFFFC;

    private final Bus bus;

    private int a;
    private int x;
    private int y;
    private int sp = 0xFD;
    private int pc;
    private int p = UNUSED | INTERRUPT;
    /** 1 when the last indexed address crossed a page, costing reads a cycle. */
    private int crossed;

    public Cpu6502(Bus bus) {
        this.bus = bus;
    }

    public void reset() {
        sp = 0xFD;
        p |= INTERRUPT;
        pc = read16(RESET_VECTOR);
    }

    /** Executes one instruction and returns the cycles it took. */
    public int step() {
        int opcodeAddress = pc;
        int opcode = fetch();
        return switch (opcode) {
            // Loads
            case 0xA9 -> { a = load(immediate()); yield 2; }
            case 0xA5 -> { a = load(zeroPage()); yield 3; }
            case 0xB5 -> { a = load(zeroPageX()); yield 4; }
            case 0xAD -> { a = load(absolute()); yield 4; }
            case 0xBD -> { a = load(absoluteX()); yield 4 + crossed; }
            case 0xB9 -> { a = load(absoluteY()); yield 4 + crossed; }
            case 0xA1 -> { a = load(indirectX()); yield 6; }
            case 0xB1 -> { a = load(indirectY()); yield 5 + crossed; }
            case 0xA2 -> { x = load(immediate()); yield 2; }
            case 0xA6 -> { x = load(zeroPage()); yield 3; }
            case 0xB6 -> { x = load(zeroPageY()); yield 4; }
            case 0xAE -> { x = load(absolute()); yield 4; }
            case 0xBE -> { x = load(absoluteY()); yield 4 + crossed; }
            case 0xA0 -> { y = load(immediate()); yield 2; }
            case 0xA4 -> { y = load(zeroPage()); yield 3; }
            case 0xB4 -> { y = load(zeroPageX()); yield 4; }
            case 0xAC -> { y = load(absolute()); yield 4; }
            case 0xBC -> { y = load(absoluteX()); yield 4 + crossed; }
            // Stores
            case 0x85 -> store(zeroPage(), a, 3);
            case 0x95 -> store(zeroPageX(), a, 4);
            case 0x8D -> store(absolute(), a, 4);
            case 0x9D -> store(absoluteX(), a, 5);
            case 0x99 -> store(absoluteY(), a, 5);
            case 0x81 -> store(indirectX(), a, 6);
            case 0x91 -> store(indirectY(), a, 6);
            case 0x86 -> store(zeroPage(), x, 3);
            case 0x96 -> store(zeroPageY(), x, 4);
            case 0x8E -> store(absolute(), x, 4);
            case 0x84 -> store(zeroPage(), y, 3);
            case 0x94 -> store(zeroPageX(), y, 4);
            case 0x8C -> store(absolute(), y, 4);
            default -> {
                pc = opcodeAddress;
                throw new IllegalStateException(
                        "Unsupported opcode $%02X at $%04X".formatted(opcode, opcodeAddress));
            }
        };
    }

    public int a() {
        return a;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int sp() {
        return sp;
    }

    public int pc() {
        return pc;
    }

    public void setPc(int address) {
        pc = address & 0xFFFF;
    }

    /** The status register, NV-BDIZC. */
    public int status() {
        return p;
    }

    private int fetch() {
        int value = bus.read(pc);
        pc = (pc + 1) & 0xFFFF;
        return value;
    }

    private int fetch16() {
        int low = fetch();
        return low | (fetch() << 8);
    }

    private int read16(int address) {
        return bus.read(address) | (bus.read((address + 1) & 0xFFFF) << 8);
    }

    // Addressing modes: each returns the operand's address.

    private int immediate() {
        int address = pc;
        pc = (pc + 1) & 0xFFFF;
        return address;
    }

    private int zeroPage() {
        return fetch();
    }

    private int zeroPageX() {
        return (fetch() + x) & 0xFF;
    }

    private int zeroPageY() {
        return (fetch() + y) & 0xFF;
    }

    private int absolute() {
        return fetch16();
    }

    private int absoluteX() {
        return indexed(fetch16(), x);
    }

    private int absoluteY() {
        return indexed(fetch16(), y);
    }

    private int indirectX() {
        return zeroPagePointer((fetch() + x) & 0xFF);
    }

    private int indirectY() {
        return indexed(zeroPagePointer(fetch()), y);
    }

    private int zeroPagePointer(int zp) {
        return bus.read(zp) | (bus.read((zp + 1) & 0xFF) << 8);
    }

    private int indexed(int base, int index) {
        int address = (base + index) & 0xFFFF;
        crossed = (base ^ address) > 0xFF ? 1 : 0;
        return address;
    }

    private int load(int address) {
        return setNZ(bus.read(address));
    }

    private int store(int address, int value, int cycles) {
        bus.write(address, value);
        return cycles;
    }

    private int setNZ(int value) {
        setFlag(ZERO, value == 0);
        setFlag(NEGATIVE, (value & 0x80) != 0);
        return value;
    }

    private void setFlag(int flag, boolean on) {
        p = on ? p | flag : p & ~flag;
    }
}
