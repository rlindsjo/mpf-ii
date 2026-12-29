package net.tilialacus.mpf2.app;

import java.awt.Component;
import java.io.File;
import java.io.UncheckedIOException;

import javax.swing.JFileChooser;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.TapeContents;

/** Choosing the file that SAVE and LOAD use. */
final class TapeMenu extends JMenu {

    private static final long serialVersionUID = 1L;

    private final transient Mpf2Machine machine;
    private final JMenuItem contents = new JMenuItem("Contents...");
    private final JMenuItem rewind = new JMenuItem("Rewind");
    private final JMenuItem eject = new JMenuItem("Eject");
    private transient FileTape inserted;
    private File last;

    TapeMenu(Component parent, Mpf2Machine machine) {
        super("Tape");
        this.machine = machine;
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
        rewind.addActionListener(event -> inserted.rewind());
        eject.addActionListener(event -> {
            machine.ejectTape();
            inserted = null;
            setText("Tape");
            enableTapeItems(false);
        });
        contents.addActionListener(event -> showContents(parent, inserted));

        add(insert);
        add(contents);
        add(rewind);
        add(eject);
    }

    /** Puts the tape in the recorder, rewound. */
    void insert(File file) {
        last = file;
        inserted = new FileTape(file.toPath());
        machine.insertTape(inserted);
        setText("Tape: " + file.getName());
        enableTapeItems(true);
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

    private static void showContents(Component parent, FileTape tape) {
        try {
            JTextArea list = new JTextArea(TapeListing.of(TapeContents.of(tape.blocks())), 12, 36);
            list.setEditable(false);
            JOptionPane.showMessageDialog(parent, new JScrollPane(list), "Tape contents",
                    JOptionPane.PLAIN_MESSAGE);
        } catch (UncheckedIOException e) {
            JOptionPane.showMessageDialog(parent, e.getCause().getMessage(), "Tape contents",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
