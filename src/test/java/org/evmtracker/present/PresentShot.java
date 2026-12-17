package org.evmtracker.present;

import javax.swing.*;
import java.io.File;
import java.time.LocalDate;
import java.util.Arrays;

/** Developer aid: opens present mode on one tracker; press keys with a Robot and take a screenshot. */
public class PresentShot {
    public static void main(String[] a) throws Exception {
        Summary s = Summary.read(new File(a[0]), LocalDate.now());
        SwingUtilities.invokeAndWait(() -> PresentWindow.show(null, Deck.forPortfolio("PMO", Arrays.asList(s))));
        Thread.sleep(Long.parseLong(a[1]));
        System.exit(0);
    }
}
