package net.tilialacus.mpf2.core;

import java.util.function.IntUnaryOperator;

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
    private static final int NMI_VECTOR = 0xFFFA;
    private static final int RESET_VECTOR = 0xFFFC;
    private static final int IRQ_VECTOR = 0xFFFE;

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

    /** Signals a maskable interrupt; returns the cycles taken, 0 if masked. */
    public int irq() {
        return (p & INTERRUPT) != 0 ? 0 : interrupt(IRQ_VECTOR, p & ~BREAK);
    }

    public int nmi() {
        return interrupt(NMI_VECTOR, p & ~BREAK);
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
            // Transfers
            case 0xAA -> { x = setNZ(a); yield 2; }
            case 0xA8 -> { y = setNZ(a); yield 2; }
            case 0x8A -> { a = setNZ(x); yield 2; }
            case 0x98 -> { a = setNZ(y); yield 2; }
            case 0xBA -> { x = setNZ(sp); yield 2; }
            case 0x9A -> { sp = x; yield 2; }
            // Stack
            case 0x48 -> { push(a); yield 3; }
            case 0x08 -> { push(p | BREAK); yield 3; }
            case 0x68 -> { a = setNZ(pull()); yield 4; }
            case 0x28 -> { setStatus(pull()); yield 4; }
            // Flags
            case 0x18 -> { setFlag(CARRY, false); yield 2; }
            case 0x38 -> { setFlag(CARRY, true); yield 2; }
            case 0x58 -> { setFlag(INTERRUPT, false); yield 2; }
            case 0x78 -> { setFlag(INTERRUPT, true); yield 2; }
            case 0xB8 -> { setFlag(OVERFLOW, false); yield 2; }
            case 0xD8 -> { setFlag(DECIMAL, false); yield 2; }
            case 0xF8 -> { setFlag(DECIMAL, true); yield 2; }
            case 0xEA -> 2;
            // Increment and decrement
            case 0xE8 -> { x = increment(x); yield 2; }
            case 0xC8 -> { y = increment(y); yield 2; }
            case 0xCA -> { x = decrement(x); yield 2; }
            case 0x88 -> { y = decrement(y); yield 2; }
            case 0xE6 -> modify(zeroPage(), this::increment, 5);
            case 0xF6 -> modify(zeroPageX(), this::increment, 6);
            case 0xEE -> modify(absolute(), this::increment, 6);
            case 0xFE -> modify(absoluteX(), this::increment, 7);
            case 0xC6 -> modify(zeroPage(), this::decrement, 5);
            case 0xD6 -> modify(zeroPageX(), this::decrement, 6);
            case 0xCE -> modify(absolute(), this::decrement, 6);
            case 0xDE -> modify(absoluteX(), this::decrement, 7);
            // Logic
            case 0x09 -> { a = setNZ(a | bus.read(immediate())); yield 2; }
            case 0x05 -> { a = setNZ(a | bus.read(zeroPage())); yield 3; }
            case 0x15 -> { a = setNZ(a | bus.read(zeroPageX())); yield 4; }
            case 0x0D -> { a = setNZ(a | bus.read(absolute())); yield 4; }
            case 0x1D -> { a = setNZ(a | bus.read(absoluteX())); yield 4 + crossed; }
            case 0x19 -> { a = setNZ(a | bus.read(absoluteY())); yield 4 + crossed; }
            case 0x01 -> { a = setNZ(a | bus.read(indirectX())); yield 6; }
            case 0x11 -> { a = setNZ(a | bus.read(indirectY())); yield 5 + crossed; }
            case 0x29 -> { a = setNZ(a & bus.read(immediate())); yield 2; }
            case 0x25 -> { a = setNZ(a & bus.read(zeroPage())); yield 3; }
            case 0x35 -> { a = setNZ(a & bus.read(zeroPageX())); yield 4; }
            case 0x2D -> { a = setNZ(a & bus.read(absolute())); yield 4; }
            case 0x3D -> { a = setNZ(a & bus.read(absoluteX())); yield 4 + crossed; }
            case 0x39 -> { a = setNZ(a & bus.read(absoluteY())); yield 4 + crossed; }
            case 0x21 -> { a = setNZ(a & bus.read(indirectX())); yield 6; }
            case 0x31 -> { a = setNZ(a & bus.read(indirectY())); yield 5 + crossed; }
            case 0x49 -> { a = setNZ(a ^ bus.read(immediate())); yield 2; }
            case 0x45 -> { a = setNZ(a ^ bus.read(zeroPage())); yield 3; }
            case 0x55 -> { a = setNZ(a ^ bus.read(zeroPageX())); yield 4; }
            case 0x4D -> { a = setNZ(a ^ bus.read(absolute())); yield 4; }
            case 0x5D -> { a = setNZ(a ^ bus.read(absoluteX())); yield 4 + crossed; }
            case 0x59 -> { a = setNZ(a ^ bus.read(absoluteY())); yield 4 + crossed; }
            case 0x41 -> { a = setNZ(a ^ bus.read(indirectX())); yield 6; }
            case 0x51 -> { a = setNZ(a ^ bus.read(indirectY())); yield 5 + crossed; }
            case 0x24 -> { bit(bus.read(zeroPage())); yield 3; }
            case 0x2C -> { bit(bus.read(absolute())); yield 4; }
            // Arithmetic and comparison
            case 0x69 -> { addWithCarry(bus.read(immediate())); yield 2; }
            case 0x65 -> { addWithCarry(bus.read(zeroPage())); yield 3; }
            case 0x75 -> { addWithCarry(bus.read(zeroPageX())); yield 4; }
            case 0x6D -> { addWithCarry(bus.read(absolute())); yield 4; }
            case 0x7D -> { addWithCarry(bus.read(absoluteX())); yield 4 + crossed; }
            case 0x79 -> { addWithCarry(bus.read(absoluteY())); yield 4 + crossed; }
            case 0x61 -> { addWithCarry(bus.read(indirectX())); yield 6; }
            case 0x71 -> { addWithCarry(bus.read(indirectY())); yield 5 + crossed; }
            case 0xE9 -> { subtractWithCarry(bus.read(immediate())); yield 2; }
            case 0xE5 -> { subtractWithCarry(bus.read(zeroPage())); yield 3; }
            case 0xF5 -> { subtractWithCarry(bus.read(zeroPageX())); yield 4; }
            case 0xED -> { subtractWithCarry(bus.read(absolute())); yield 4; }
            case 0xFD -> { subtractWithCarry(bus.read(absoluteX())); yield 4 + crossed; }
            case 0xF9 -> { subtractWithCarry(bus.read(absoluteY())); yield 4 + crossed; }
            case 0xE1 -> { subtractWithCarry(bus.read(indirectX())); yield 6; }
            case 0xF1 -> { subtractWithCarry(bus.read(indirectY())); yield 5 + crossed; }
            case 0xC9 -> { compare(a, bus.read(immediate())); yield 2; }
            case 0xC5 -> { compare(a, bus.read(zeroPage())); yield 3; }
            case 0xD5 -> { compare(a, bus.read(zeroPageX())); yield 4; }
            case 0xCD -> { compare(a, bus.read(absolute())); yield 4; }
            case 0xDD -> { compare(a, bus.read(absoluteX())); yield 4 + crossed; }
            case 0xD9 -> { compare(a, bus.read(absoluteY())); yield 4 + crossed; }
            case 0xC1 -> { compare(a, bus.read(indirectX())); yield 6; }
            case 0xD1 -> { compare(a, bus.read(indirectY())); yield 5 + crossed; }
            case 0xE0 -> { compare(x, bus.read(immediate())); yield 2; }
            case 0xE4 -> { compare(x, bus.read(zeroPage())); yield 3; }
            case 0xEC -> { compare(x, bus.read(absolute())); yield 4; }
            case 0xC0 -> { compare(y, bus.read(immediate())); yield 2; }
            case 0xC4 -> { compare(y, bus.read(zeroPage())); yield 3; }
            case 0xCC -> { compare(y, bus.read(absolute())); yield 4; }
            // Shifts and rotates
            case 0x0A -> { a = asl(a); yield 2; }
            case 0x06 -> modify(zeroPage(), this::asl, 5);
            case 0x16 -> modify(zeroPageX(), this::asl, 6);
            case 0x0E -> modify(absolute(), this::asl, 6);
            case 0x1E -> modify(absoluteX(), this::asl, 7);
            case 0x2A -> { a = rol(a); yield 2; }
            case 0x26 -> modify(zeroPage(), this::rol, 5);
            case 0x36 -> modify(zeroPageX(), this::rol, 6);
            case 0x2E -> modify(absolute(), this::rol, 6);
            case 0x3E -> modify(absoluteX(), this::rol, 7);
            case 0x4A -> { a = lsr(a); yield 2; }
            case 0x46 -> modify(zeroPage(), this::lsr, 5);
            case 0x56 -> modify(zeroPageX(), this::lsr, 6);
            case 0x4E -> modify(absolute(), this::lsr, 6);
            case 0x5E -> modify(absoluteX(), this::lsr, 7);
            case 0x6A -> { a = ror(a); yield 2; }
            case 0x66 -> modify(zeroPage(), this::ror, 5);
            case 0x76 -> modify(zeroPageX(), this::ror, 6);
            case 0x6E -> modify(absolute(), this::ror, 6);
            case 0x7E -> modify(absoluteX(), this::ror, 7);
            // Branches
            case 0x10 -> branch((p & NEGATIVE) == 0);
            case 0x30 -> branch((p & NEGATIVE) != 0);
            case 0x50 -> branch((p & OVERFLOW) == 0);
            case 0x70 -> branch((p & OVERFLOW) != 0);
            case 0x90 -> branch((p & CARRY) == 0);
            case 0xB0 -> branch((p & CARRY) != 0);
            case 0xD0 -> branch((p & ZERO) == 0);
            case 0xF0 -> branch((p & ZERO) != 0);
            // Jumps, subroutines and interrupts
            case 0x4C -> { pc = fetch16(); yield 3; }
            case 0x6C -> jumpIndirect();
            case 0x20 -> jumpToSubroutine();
            case 0x60 -> { returnFromSubroutine(); yield 6; }
            case 0x40 -> { setStatus(pull()); pc = pull16(); yield 6; }
            case 0x00 -> {
                pc = (pc + 1) & 0xFFFF; // BRK skips the byte after it
                yield interrupt(IRQ_VECTOR, p | BREAK);
            }
            default -> {
                pc = opcodeAddress;
                throw new IllegalStateException(
                        "Unsupported opcode $%02X at $%04X".formatted(opcode, opcodeAddress));
            }
        };
    }

    /** What RTS does, for code that stands in for a ROM routine. */
    void returnFromSubroutine() {
        pc = (pull16() + 1) & 0xFFFF;
    }

    void setA(int value) {
        a = value & 0xFF;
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

    private void push(int value) {
        bus.write(STACK | sp, value);
        sp = (sp - 1) & 0xFF;
    }

    private int pull() {
        sp = (sp + 1) & 0xFF;
        return bus.read(STACK | sp);
    }

    /** B and the unused bit are not real latches; pulling leaves B clear. */
    private void setStatus(int value) {
        p = (value & ~BREAK) | UNUSED;
    }

    private int modify(int address, IntUnaryOperator operation, int cycles) {
        bus.write(address, operation.applyAsInt(bus.read(address)));
        return cycles;
    }

    private int increment(int value) {
        return setNZ((value + 1) & 0xFF);
    }

    private int decrement(int value) {
        return setNZ((value - 1) & 0xFF);
    }

    private void bit(int value) {
        setFlag(ZERO, (a & value) == 0);
        setFlag(NEGATIVE, (value & 0x80) != 0);
        setFlag(OVERFLOW, (value & 0x40) != 0);
    }

    /** NMOS behaviour: in decimal mode Z comes from the binary sum, N and V from a half adjusted one. */
    private void addWithCarry(int value) {
        int carry = p & CARRY;
        int sum = a + value + carry;
        boolean decimal = (p & DECIMAL) != 0;
        if (decimal) {
            int low = (a & 0x0F) + (value & 0x0F) + carry;
            if (low > 9) {
                low = ((low + 6) & 0x0F) + 0x10;
            }
            sum = (a & 0xF0) + (value & 0xF0) + low;
        }
        setFlag(ZERO, ((a + value + carry) & 0xFF) == 0);
        setFlag(NEGATIVE, (sum & 0x80) != 0);
        setFlag(OVERFLOW, (~(a ^ value) & (a ^ sum) & 0x80) != 0);
        if (decimal && sum >= 0xA0) {
            sum += 0x60;
        }
        setFlag(CARRY, sum > 0xFF);
        a = sum & 0xFF;
    }

    /** NMOS behaviour: all flags come from the binary difference, even in decimal mode. */
    private void subtractWithCarry(int value) {
        int borrow = 1 - (p & CARRY);
        int difference = a - value - borrow;
        setFlag(CARRY, difference >= 0);
        setFlag(OVERFLOW, ((a ^ value) & (a ^ difference) & 0x80) != 0);
        setNZ(difference & 0xFF);
        if ((p & DECIMAL) != 0) {
            int low = (a & 0x0F) - (value & 0x0F) - borrow;
            if (low < 0) {
                low = ((low - 6) & 0x0F) - 0x10;
            }
            difference = (a & 0xF0) - (value & 0xF0) + low;
            if (difference < 0) {
                difference -= 0x60;
            }
        }
        a = difference & 0xFF;
    }

    private void compare(int register, int value) {
        setFlag(CARRY, register >= value);
        setNZ((register - value) & 0xFF);
    }

    private int shiftLeft(int value, int carryIn) {
        setFlag(CARRY, (value & 0x80) != 0);
        return setNZ(((value << 1) | carryIn) & 0xFF);
    }

    private int shiftRight(int value, int carryIn) {
        setFlag(CARRY, (value & 0x01) != 0);
        return setNZ((value >> 1) | (carryIn << 7));
    }

    private int asl(int value) {
        return shiftLeft(value, 0);
    }

    private int rol(int value) {
        return shiftLeft(value, p & CARRY);
    }

    private int lsr(int value) {
        return shiftRight(value, 0);
    }

    private int ror(int value) {
        return shiftRight(value, p & CARRY);
    }

    private void push16(int value) {
        push((value >> 8) & 0xFF);
        push(value & 0xFF);
    }

    private int pull16() {
        int low = pull();
        return low | (pull() << 8);
    }

    private int branch(boolean taken) {
        int offset = (byte) fetch();
        if (!taken) {
            return 2;
        }
        int target = (pc + offset) & 0xFFFF;
        int cycles = (pc ^ target) > 0xFF ? 4 : 3;
        pc = target;
        return cycles;
    }

    /** The NMOS chip never carries into the pointer's high byte. */
    private int jumpIndirect() {
        int pointer = fetch16();
        int high = (pointer & 0xFF00) | ((pointer + 1) & 0xFF);
        pc = bus.read(pointer) | (bus.read(high) << 8);
        return 5;
    }

    private int jumpToSubroutine() {
        int target = fetch16();
        push16((pc - 1) & 0xFFFF);
        pc = target;
        return 6;
    }

    private int interrupt(int vector, int pushedStatus) {
        push16(pc);
        push(pushedStatus);
        p |= INTERRUPT;
        pc = read16(vector);
        return 7;
    }
}
