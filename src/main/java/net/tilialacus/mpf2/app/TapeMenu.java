package net.tilialacus.mpf2.app;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;

import javax.swing.JFileChooser;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.ListSelectionModel;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.TapeContents;
import net.tilialacus.mpf2.core.TapeContents.Entry;
import net.tilialacus.mpf2.core.TapeContents.Place;
import net.tilialacus.mpf2.core.TapeRecording;

/** Choosing the file that SAVE and LOAD use. */
final class TapeMenu extends JMenu {

    private static final long serialVersionUID = 1L;

    private final transient Mpf2Machine machine;
    private final JMenuItem contents = new JMenuItem("Contents...");
    private final JMenuItem rewind = new JMenuItem("Rewind");
    private final JMenuItem eject = new JMenuItem("Eject");
    private transient FileTape inserted;
    private File last;

    private final transient Runnable reset;

    /** {@code reset} presses the machine's Reset key, and sees that it is running. */
    TapeMenu(Component parent, Mpf2Machine machine, Runnable reset) {
        super("Tape");
        this.machine = machine;
        this.reset = reset;
        JMenuItem insert = new JMenuItem("Insert...");
        enableTapeItems(false);

        insert.addActionListener(event -> {
            File start = suggestion(last, System.getProperty("user.dir"));
            JFileChooser chooser = new JFileChooser(start.getParentFile());
            chooser.setSelectedFile(start);
            // A new name makes an empty tape; the file appears on the first SAVE.
            if (chooser.showDialog(parent, "Insert tape") == JFileChooser.APPROVE_OPTION) {
                insert(chooser.getSelectedFile());
            }
        });
        rewind.addActionListener(event -> {
            if (inserted != null) {
                inserted.rewind();
            } else {
                machine.rewindRecording();
            }
        });
        eject.addActionListener(event -> {
            machine.ejectTape();
            inserted = null;
            setText("Tape");
            enableTapeItems(false);
        });
        contents.addActionListener(event -> showContents(parent));

        add(insert);
        add(contents);
        add(rewind);
        add(eject);
    }

    /** Puts the tape in the recorder, rewound. */
    void insert(File file) {
        if (file.getName().toLowerCase(Locale.ROOT).endsWith(".wav")) {
            TapeRecording recording;
            try {
                recording = TapeRecording.read(file.toPath());
            } catch (IOException e) {
                JOptionPane.showMessageDialog(getParent(), e.getMessage(), "Insert tape", JOptionPane.ERROR_MESSAGE);
                return;
            }
            inserted = null;
            machine.insertRecording(recording);
        } else {
            inserted = new FileTape(file.toPath());
            machine.insertTape(inserted);
        }
        last = file;
        setText("Tape: " + file.getName());
        enableTapeItems(true);
        // A recording has no list of what is on it.
        contents.setEnabled(inserted != null);
    }

    private void enableTapeItems(boolean enabled) {
        contents.setEnabled(enabled);
        rewind.setEnabled(enabled);
        eject.setEnabled(enabled);
    }

    /** The tape used last, or else one in the folder the emulator was started from. */
    static File suggestion(File last, String startedIn) {
        return last != null ? last : new File(startedIn, "programs.tape");
    }

    private void showContents(Component parent) {
        try {
            List<Place> places = TapeContents.places(inserted.blocks());
            List<Entry> entries = places.stream().map(Place::entry).toList();
            if (entries.isEmpty()) {
                JOptionPane.showMessageDialog(parent, TapeListing.of(entries), "Tape contents",
                        JOptionPane.PLAIN_MESSAGE);
                return;
            }
            JList<String> list = new JList<>(TapeListing.lines(entries).toArray(String[]::new));
            list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            list.setSelectedIndex(0);
            list.setVisibleRowCount(12);
            String[] choices = {"Load and Run", "Load", "Close"};
            int choice = JOptionPane.showOptionDialog(parent, new JScrollPane(list), "Tape contents",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, choices, choices[0]);
            if (choice != 0 && choice != 1) {
                return;
            }
            Place place = places.get(list.getSelectedIndex());
            if (!TapeLoader.canLoad(place)) {
                JOptionPane.showMessageDialog(parent, "That is data, not a program.", "Tape contents",
                        JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            // Back to the BASIC prompt, whatever was going on.
            reset.run();
            TapeLoader.load(machine, inserted, place, choice == 0);
        } catch (UncheckedIOException e) {
            JOptionPane.showMessageDialog(parent, e.getCause().getMessage(), "Tape contents",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
