package net.tilialacus.mpf2.app;

import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.File;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Optional;

import javax.swing.ButtonGroup;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import net.tilialacus.mpf2.core.ClockPacer;
import net.tilialacus.mpf2.core.Mpf2Bus;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.PastedText;
import net.tilialacus.mpf2.core.PrinterPaper;
import net.tilialacus.mpf2.core.Speaker;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TvStandard;

public final class Main {

    private static final String TITLE = "MPF-II";
    private static final int SCALE = 3;
    private static final int FRAME_MILLIS = 1000 / 60;
    /** How much faster the machine runs while pasted text goes in or audio is used. */
    private static final int PASTE_SPEED = 10;

    private Main() {
    }

    public static void main(String[] args) {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        // The one argument is a tape to start with, as if inserted from the menu.
        if (args.length > 1 || args.length == 1 && new File(args[0]).isDirectory()) {
            System.err.println("usage: mpf-ii [tape]");
            System.exit(2);
        }
        File tape = args.length == 1 ? new File(args[0]).getAbsoluteFile() : null;
        SwingUtilities.invokeLater(() -> {
            if (rom.isPresent()) {
                run(rom.get(), tape);
            } else {
                showTestPattern();
            }
        });
    }

    /** Everything, emulation included, runs on the Swing thread: a frame takes little time. */
    private static void run(SystemRom rom, File tape) {
        Mpf2Machine machine = new Mpf2Machine(rom);
        PrinterPaper paper = new PrinterPaper(rom);
        machine.connectPrinter(paper::accept);
        PrinterFiles printer = new PrinterFiles(paper, Path.of(""));
        SoundOutput sound = SoundOutput.open();
        machine.connectSpeaker(new Speaker(SoundOutput.SAMPLE_RATE));
        JCheckBoxMenuItem soundOn = new JCheckBoxMenuItem("Sound", true);
        FrameRenderer renderer = new FrameRenderer();
        renderer.setPersistence(true);
        renderer.setColourStyle(ColourStyle.SMOOTH);
        ScreenPanel screen = new ScreenPanel(renderer.render(machine.screen()), SCALE);
        JFrame window = open(screen, TITLE);

        ClockPacer pacer = new ClockPacer(System.nanoTime());
        JCheckBoxMenuItem pause = pauseItem();
        pause.addActionListener(event -> window.setTitle(pause.isSelected() ? TITLE + " - paused" : TITLE));
        // Once a second is often enough, and a print out is then mostly complete.
        Timer printing = new Timer(1000, event -> save(printer));
        printing.start();
        Timer refresh = new Timer(FRAME_MILLIS, null);
        refresh.addActionListener(event -> {
            try {
                // Asked for even when paused, so that no time is owed afterwards.
                long cycles = pacer.cyclesUntil(System.nanoTime());
                if (!pause.isSelected()) {
                    boolean hurry = machine.typist().pasting() || machine.usingRecording();
                    machine.run(hurry ? cycles * PASTE_SPEED : cycles);
                    // Hurried sound would be noise, so it is taken and thrown away.
                    short[] samples = machine.sound();
                    if (!hurry && soundOn.isSelected()) {
                        sound.play(samples);
                    }
                }
            } catch (IllegalStateException | UncheckedIOException e) {
                // An undocumented opcode or a bad tape file: freeze and say why.
                refresh.stop();
                window.setTitle(TITLE + " - halted: " + e.getMessage());
            }
            renderer.render(machine.screen());
            screen.repaint();
        });
        refresh.start();

        Runnable resume = () -> {
            pause.setSelected(false);
            window.setTitle(TITLE);
            refresh.start();
        };
        Runnable reset = () -> {
            machine.reset();
            paper.abandonLine();
            resume.run();
        };
        Runnable powerCycle = () -> {
            machine.powerCycle();
            paper.abandonLine();
            resume.run();
        };
        JMenuBar menus = menu(reset, powerCycle, renderer, machine);
        menus.getMenu(0).add(pause, 2);
        menus.getMenu(0).add(soundOn, 3);
        menus.add(editMenu(window, machine));
        TapeMenu tapes = new TapeMenu(window, machine, reset);
        if (tape != null) {
            tapes.insert(tape);
        }
        menus.add(tapes);
        window.setJMenuBar(menus);
        window.pack();
        connectKeyboard(screen, new KeyboardInput(machine.typist()));
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                refresh.stop();
                printing.stop();
                sound.close();
                save(printer);
            }
        });
    }

    private static void save(PrinterFiles printer) {
        try {
            printer.save();
        } catch (IOException e) {
            System.err.println("mpf-ii: cannot write the printer's files: " + e);
        }
    }

    private static JMenuBar menu(Runnable reset, Runnable powerCycle, FrameRenderer renderer, Mpf2Machine machine) {
        JMenuItem item = new JMenuItem("Reset");
        item.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F12, 0));
        item.addActionListener(event -> reset.run());
        JMenuItem power = new JMenuItem("Power Cycle");
        power.addActionListener(event -> powerCycle.run());
        JCheckBoxMenuItem monochrome = new JCheckBoxMenuItem("Black and White Monitor");
        monochrome.addActionListener(event -> renderer.setMonochromeMonitor(monochrome.isSelected()));
        JCheckBoxMenuItem persistence = new JCheckBoxMenuItem("Phosphor Persistence", true);
        persistence.addActionListener(event -> renderer.setPersistence(persistence.isSelected()));
        JCheckBoxMenuItem floatingBus = new JCheckBoxMenuItem("Floating Bus");
        floatingBus.addActionListener(event -> machine.setFloatingBus(floatingBus.isSelected()));
        JMenu menu = new JMenu("Machine");
        menu.add(item);
        menu.add(power);
        menu.add(monochrome);
        menu.add(persistence);
        menu.add(floatingBus);
        menu.addSeparator();
        ButtonGroup styles = new ButtonGroup();
        for (ColourStyle style : ColourStyle.values()) {
            JRadioButtonMenuItem choice = new JRadioButtonMenuItem(style.label, style == ColourStyle.SMOOTH);
            choice.addActionListener(event -> renderer.setColourStyle(style));
            styles.add(choice);
            menu.add(choice);
        }
        menu.addSeparator();
        ButtonGroup televisions = new ButtonGroup();
        for (TvStandard standard : TvStandard.values()) {
            String name = standard == TvStandard.PAL ? "50 Hz (PAL)" : "60 Hz (NTSC)";
            JRadioButtonMenuItem choice = new JRadioButtonMenuItem(name, standard == TvStandard.PAL);
            choice.addActionListener(event -> machine.setTvStandard(standard));
            televisions.add(choice);
            menu.add(choice);
        }
        JMenuBar bar = new JMenuBar();
        bar.add(menu);
        return bar;
    }

    private static JCheckBoxMenuItem pauseItem() {
        JCheckBoxMenuItem pause = new JCheckBoxMenuItem("Pause");
        // Command+P on a Mac. Ctrl+P belongs to the MPF-II.
        boolean mac = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() == KeyEvent.META_DOWN_MASK;
        pause.setAccelerator(mac
                ? KeyStroke.getKeyStroke(KeyEvent.VK_P, KeyEvent.META_DOWN_MASK)
                : KeyStroke.getKeyStroke(KeyEvent.VK_PAUSE, 0));
        return pause;
    }

    private static JMenu editMenu(JFrame window, Mpf2Machine machine) {
        JMenuItem paste = new JMenuItem("Paste");
        // Command+V on a Mac. Ctrl+V and Ctrl+Shift+V belong to the MPF-II.
        boolean mac = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() == KeyEvent.META_DOWN_MASK;
        paste.setAccelerator(mac
                ? KeyStroke.getKeyStroke(KeyEvent.VK_V, KeyEvent.META_DOWN_MASK)
                : KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, KeyEvent.SHIFT_DOWN_MASK));
        paste.addActionListener(event -> paste(window, machine));
        JMenu menu = new JMenu("Edit");
        menu.add(paste);
        return menu;
    }

    private static void paste(JFrame window, Mpf2Machine machine) {
        String text;
        try {
            text = (String) Toolkit.getDefaultToolkit().getSystemClipboard()
                    .getData(DataFlavor.stringFlavor);
        } catch (UnsupportedFlavorException | IOException e) {
            return; // nothing on the clipboard that is text
        }
        PastedText pasted = PastedText.of(text);
        pasted.strokes().forEach(machine.typist()::type);
        if (!pasted.skipped().isEmpty()) {
            JOptionPane.showMessageDialog(window,
                    "The MPF-II cannot type these, so they were left out: "
                            + String.join(" ", pasted.skipped()),
                    "Paste", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static void connectKeyboard(ScreenPanel screen, KeyboardInput input) {
        screen.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                // Command shortcuts belong to the host; AltGr also reports Ctrl.
                if (!event.isMetaDown()) {
                    input.keyPressed(event.getExtendedKeyCode(),
                            event.isControlDown() && !event.isAltDown() && !event.isAltGraphDown(),
                            event.isShiftDown());
                }
            }

            @Override
            public void keyTyped(KeyEvent event) {
                if (!event.isMetaDown()) {
                    input.keyTyped(event.getKeyChar());
                }
            }

            @Override
            public void keyReleased(KeyEvent event) {
                input.keyReleased(event.getExtendedKeyCode());
            }
        });
        screen.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent event) {
                input.focusLost();
            }
        });
        screen.setFocusable(true);
        screen.requestFocusInWindow();
    }

    private static void showTestPattern() {
        Mpf2Bus bus = new Mpf2Bus(new SystemRom(new byte[SystemRom.SIZE]));
        bus.write(0xC051, 0); // black and white, as the ROM would choose
        TestPattern.draw(bus);
        BufferedImage image = new FrameRenderer().render(bus);
        open(new ScreenPanel(image, SCALE), TITLE + " - no ROM, test pattern");
    }

    private static JFrame open(ScreenPanel screen, String title) {
        JFrame window = new JFrame(title);
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.add(screen);
        window.pack();
        window.setLocationByPlatform(true);
        window.setVisible(true);
        return window;
    }
}
