package net.tilialacus.mpf2.app;

import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.UncheckedIOException;
import java.util.Optional;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import net.tilialacus.mpf2.core.ClockPacer;
import net.tilialacus.mpf2.core.Mpf2Bus;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.SystemRom;

public final class Main {

    private static final String TITLE = "MPF-II";
    private static final int SCALE = 3;
    private static final int FRAME_MILLIS = 1000 / 60;

    private Main() {
    }

    public static void main(String[] args) {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        SwingUtilities.invokeLater(() -> {
            if (rom.isPresent()) {
                run(new Mpf2Machine(rom.get()));
            } else {
                showTestPattern();
            }
        });
    }

    /** Everything, emulation included, runs on the Swing thread: a frame takes little time. */
    private static void run(Mpf2Machine machine) {
        FrameRenderer renderer = new FrameRenderer();
        ScreenPanel screen = new ScreenPanel(renderer.render(machine.bus()), SCALE);
        JFrame window = open(screen, TITLE);

        ClockPacer pacer = new ClockPacer(System.nanoTime());
        Timer refresh = new Timer(FRAME_MILLIS, null);
        refresh.addActionListener(event -> {
            try {
                machine.run(pacer.cyclesUntil(System.nanoTime()));
            } catch (IllegalStateException | UncheckedIOException e) {
                // An undocumented opcode or a bad tape file: freeze and say why.
                refresh.stop();
                window.setTitle(TITLE + " - halted: " + e.getMessage());
            }
            renderer.render(machine.bus());
            screen.repaint();
        });
        refresh.start();

        JMenuBar menus = menu(() -> {
            machine.reset();
            window.setTitle(TITLE);
            refresh.start();
        });
        menus.add(new TapeMenu(window, machine));
        window.setJMenuBar(menus);
        window.pack();
        connectKeyboard(screen, new KeyboardInput(machine.typist()));
        window.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent event) {
                refresh.stop();
            }
        });
    }

    private static JMenuBar menu(Runnable reset) {
        JMenuItem item = new JMenuItem("Reset");
        item.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F12, 0));
        item.addActionListener(event -> reset.run());
        JMenu menu = new JMenu("Machine");
        menu.add(item);
        JMenuBar bar = new JMenuBar();
        bar.add(menu);
        return bar;
    }

    private static void connectKeyboard(ScreenPanel screen, KeyboardInput input) {
        screen.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                // Command shortcuts belong to the host; AltGr also reports Ctrl.
                if (!event.isMetaDown()) {
                    input.keyPressed(event.getKeyCode(),
                            event.isControlDown() && !event.isAltDown() && !event.isAltGraphDown());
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
                input.keyReleased(event.getKeyCode());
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
