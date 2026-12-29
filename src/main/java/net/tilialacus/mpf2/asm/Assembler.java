package net.tilialacus.mpf2.asm;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import net.tilialacus.mpf2.asm.Opcodes.Mode;

/**
 * A small two pass 6502 assembler.
 *
 * <pre>
 *         .org $4000          ; where the program is loaded, needed first
 * COUNT = 10                  ; a constant
 * start:  LDX #COUNT          ; labels end with a colon
 *         LDA table-1,X
 *         BNE start
 *         RTS
 * table:  .byte 1, $02, %11, 'A'
 *         .word start
 *         .res 16             ; 16 zero bytes
 * </pre>
 *
 * Expressions are numbers, symbols and {@code *} (the current address) joined by
 * {@code + - * /}, multiplication first, optionally led by {@code <} or
 * {@code >} for the low or high byte. An operand uses the zero page form when its value is known to be
 * below 256 where it is used.
 */
public final class Assembler {

    private static final Pattern CONSTANT = Pattern.compile("([A-Za-z_]\\w*)\\s*=\\s*(.+)");
    private static final Pattern LABEL = Pattern.compile("([A-Za-z_]\\w*):\\s*(.*)");
    private static final Pattern TOKEN =
            Pattern.compile("\\s*(\\$[0-9A-Fa-f]+|%[01]+|\\d+|'.'|[A-Za-z_]\\w*|[-+*/])\\s*");
    /** A comma that is not itself inside a character literal. */
    private static final Pattern SEPARATOR = Pattern.compile(",(?=(?:[^']|'.')*$)");

    private final Map<String, Integer> symbols = new TreeMap<>();
    /** Whether each instruction, in order, was given the zero page form in pass one. */
    private final List<Boolean> zeroPage = new ArrayList<>();
    private ByteArrayOutputStream output;
    private boolean finalPass;
    private int instruction;
    private int origin;
    private int pc;
    private int line;

    private Assembler() {
    }

    /** @throws AssemblyException naming the first line that is wrong */
    public static Program assemble(String source) {
        Assembler assembler = new Assembler();
        assembler.pass(source, false);
        assembler.pass(source, true);
        return new Program(assembler.origin, assembler.output.toByteArray(), Map.copyOf(assembler.symbols));
    }

    private void pass(String source, boolean last) {
        finalPass = last;
        output = new ByteArrayOutputStream();
        instruction = 0;
        origin = -1;
        line = 0;
        for (String text : source.lines().toList()) {
            line++;
            statement(withoutComment(text).strip());
        }
    }

    private void statement(String text) {
        Matcher constant = CONSTANT.matcher(text);
        if (constant.matches()) {
            define(constant.group(1), value(constant.group(2)));
            return;
        }
        Matcher label = LABEL.matcher(text);
        if (label.matches()) {
            requireOrigin();
            define(label.group(1), pc);
            text = label.group(2);
        }
        if (text.isEmpty()) {
            return;
        }
        String[] parts = text.split("\\s+", 2);
        String word = parts[0].toUpperCase(Locale.ROOT);
        String operand = parts.length > 1 ? parts[1].strip() : "";
        switch (word) {
            case ".ORG" -> setOrigin(value(operand));
            case ".BYTE" -> list(operand).forEach(item -> emit(inRange(value(item), 0xFF)));
            case ".WORD" -> list(operand).forEach(item -> emitWord(inRange(value(item), 0xFFFF)));
            case ".RES" -> {
                for (int count = inRange(value(operand), 0xFFFF); count > 0; count--) {
                    emit(0);
                }
            }
            default -> instruction(word, operand);
        }
    }

    private void instruction(String mnemonic, String operand) {
        Map<Mode, Integer> modes = Opcodes.of(mnemonic);
        if (modes == null) {
            throw error("no such instruction: " + mnemonic);
        }
        String upper = operand.toUpperCase(Locale.ROOT);
        String expression = operand;
        Mode mode;
        if (operand.isEmpty() || upper.equals("A")) {
            mode = modes.containsKey(Mode.IMPLIED) ? Mode.IMPLIED : Mode.ACCUMULATOR;
            expression = null;
        } else if (operand.startsWith("#")) {
            mode = Mode.IMMEDIATE;
            expression = operand.substring(1);
        } else if (modes.containsKey(Mode.RELATIVE)) {
            mode = Mode.RELATIVE;
        } else if (upper.matches("\\(.*,\\s*X\\s*\\)")) {
            mode = Mode.INDIRECT_X;
            expression = operand.substring(1, operand.lastIndexOf(','));
        } else if (upper.matches("\\(.*\\)\\s*,\\s*Y")) {
            mode = Mode.INDIRECT_Y;
            expression = operand.substring(1, operand.lastIndexOf(')'));
        } else if (upper.matches("\\(.*\\)")) {
            mode = Mode.INDIRECT;
            expression = operand.substring(1, operand.length() - 1);
        } else if (upper.matches(".*,\\s*[XY]")) {
            boolean x = upper.endsWith("X");
            expression = operand.substring(0, operand.lastIndexOf(','));
            mode = shortest(modes, expression, x ? Mode.ZERO_PAGE_X : Mode.ZERO_PAGE_Y,
                    x ? Mode.ABSOLUTE_X : Mode.ABSOLUTE_Y);
        } else {
            mode = shortest(modes, expression, Mode.ZERO_PAGE, Mode.ABSOLUTE);
        }

        Integer opcode = modes.get(mode);
        if (opcode == null) {
            throw error(mnemonic + " cannot be used with: " + (operand.isEmpty() ? "no operand" : operand));
        }
        requireOrigin();
        int next = pc + mode.length;
        int value = expression == null ? 0 : value(expression);
        emit(opcode);
        if (mode == Mode.RELATIVE) {
            int offset = value - next;
            if (finalPass && (offset < -128 || offset > 127)) {
                throw error("branch is too far: " + offset);
            }
            emit(offset & 0xFF);
        } else if (mode.length == 2) {
            emit(inRange(value, 0xFF));
        } else if (mode.length == 3) {
            emitWord(inRange(value, 0xFFFF));
        }
    }

    /** Both passes must agree on the length, so the choice is made once. */
    private Mode shortest(Map<Mode, Integer> modes, String expression, Mode zero, Mode absolute) {
        if (!finalPass) {
            boolean fits = modes.containsKey(zero)
                    && (!modes.containsKey(absolute) || known(expression) && value(expression) < 0x100);
            zeroPage.add(fits);
        }
        return zeroPage.get(instruction++) ? zero : absolute;
    }

    private boolean known(String expression) {
        return tokens(stripByteOperator(expression)).stream()
                .filter(token -> Character.isLetter(token.charAt(0)) || token.charAt(0) == '_')
                .allMatch(symbols::containsKey);
    }

    /** A sum of products. Unknown symbols count as zero in the first pass. */
    private int value(String expression) {
        String text = expression.strip();
        char byteOperator = text.isEmpty() ? ' ' : text.charAt(0);
        List<String> tokens = tokens(stripByteOperator(text));
        int total = 0;
        int sign = 1;
        int at = 0;
        if (!tokens.isEmpty() && (tokens.get(0).equals("-") || tokens.get(0).equals("+"))) {
            sign = tokens.get(at++).equals("-") ? -1 : 1;
        }
        while (true) {
            int product = operand(tokens, at++, expression);
            while (at < tokens.size() && (tokens.get(at).equals("*") || tokens.get(at).equals("/"))) {
                boolean times = tokens.get(at++).equals("*");
                int factor = operand(tokens, at++, expression);
                if (!times && factor == 0 && finalPass) {
                    throw error("division by zero: " + expression);
                }
                product = times ? product * factor : factor == 0 ? 0 : product / factor;
            }
            total += sign * product;
            if (at == tokens.size()) {
                break;
            }
            String operator = tokens.get(at++);
            if (!operator.equals("+") && !operator.equals("-")) {
                throw error("cannot read: " + expression);
            }
            sign = operator.equals("-") ? -1 : 1;
        }
        return switch (byteOperator) {
            case '<' -> total & 0xFF;
            case '>' -> (total >> 8) & 0xFF;
            default -> total;
        };
    }

    /** The number or name at a position; {@code *} there is the current address. */
    private int operand(List<String> tokens, int at, String expression) {
        if (at >= tokens.size() || "+-/".contains(tokens.get(at))) {
            throw error("cannot read: " + expression);
        }
        return term(tokens.get(at));
    }

    /** Empty if any part of the text is not a token. */
    private static List<String> tokens(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher token = TOKEN.matcher(text);
        int end = 0;
        while (end < text.length()) {
            if (!token.find(end) || token.start() != end) {
                return List.of();
            }
            tokens.add(token.group(1));
            end = token.end();
        }
        return tokens;
    }

    private static String stripByteOperator(String text) {
        String stripped = text.strip();
        return stripped.startsWith("<") || stripped.startsWith(">") ? stripped.substring(1).strip() : stripped;
    }

    private int term(String text) {
        return switch (text.charAt(0)) {
            case '$' -> Integer.parseInt(text.substring(1), 16);
            case '%' -> Integer.parseInt(text.substring(1), 2);
            case '\'' -> text.charAt(1);
            case '*' -> pc;
            default -> {
                if (Character.isDigit(text.charAt(0))) {
                    yield Integer.parseInt(text);
                }
                Integer symbol = symbols.get(text);
                if (symbol == null && finalPass) {
                    throw error("not defined: " + text);
                }
                yield symbol == null ? 0 : symbol;
            }
        };
    }

    private void define(String name, int value) {
        Integer old = symbols.put(name, value);
        if (!finalPass && old != null) {
            throw error("defined twice: " + name);
        }
    }

    private void setOrigin(int address) {
        if (origin >= 0) {
            throw error(".org can only be given once");
        }
        origin = inRange(address, 0xFFFF);
        pc = origin;
    }

    private void requireOrigin() {
        if (origin < 0) {
            throw error(".org must come before any code");
        }
    }

    private int inRange(int value, int max) {
        // Negative bytes and words are allowed as two's complement.
        if (finalPass && (value > max || value < -(max + 1) / 2)) {
            throw error("value out of range: " + value);
        }
        return value & max;
    }

    private void emit(int value) {
        requireOrigin();
        output.write(value);
        pc++;
    }

    private void emitWord(int value) {
        emit(value & 0xFF);
        emit(value >> 8);
    }

    /** Splits at commas outside character literals. */
    private List<String> list(String operand) {
        return List.of(SEPARATOR.split(operand, -1));
    }

    private static String withoutComment(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\'' && i + 2 < text.length() && text.charAt(i + 2) == '\'') {
                i += 2;
            } else if (text.charAt(i) == ';') {
                return text.substring(0, i);
            }
        }
        return text;
    }

    private AssemblyException error(String message) {
        return new AssemblyException("line " + line + ": " + message);
    }
}
