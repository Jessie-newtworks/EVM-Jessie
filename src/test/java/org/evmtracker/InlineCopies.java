package org.evmtracker;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.CTCell;
import org.openxmlformats.schemas.spreadsheetml.x2006.main.STCellType;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Makes copies of the golden workbooks that keep their text as inline strings, the way script-made files do.
 * The tests build these themselves instead of reading {@code samples/}: people open and save the samples while
 * trying the app, and saving one in Excel or the app moves its text to the shared-strings table.
 */
final class InlineCopies {
    private InlineCopies() {}

    static final File GOLDEN = new File("src/test/resources/golden");

    /** Copies {@code from} to {@code to} with every typed text cell as {@code <c t="inlineStr"><is><t>..</t></is></c>}. */
    static void scriptMade(File from, File to) throws IOException { copy(from, to, false); }

    /** The same, plus the {@code <v>} that app version 0.2.0 left beside the inline text when it saved. */
    static void savedBy020(File from, File to) throws IOException { copy(from, to, true); }

    private static void copy(File from, File to, boolean leftoverValue) throws IOException {
        try (InputStream in = new FileInputStream(from); XSSFWorkbook wb = new XSSFWorkbook(in)) {
            for (Sheet s : wb) for (Row row : s) for (Cell c : row) {
                if (c.getCellType() != CellType.STRING) continue;
                String text = c.getStringCellValue();
                CTCell ct = ((XSSFCell) c).getCTCell();
                ct.setT(STCellType.INLINE_STR);
                if (ct.isSetV()) ct.unsetV();
                ct.addNewIs().setT(text);
                if (leftoverValue) ct.setV(text);
            }
            if (leftoverValue) // an edit made in 0.2.0: the new text went to <v>, the old text stayed inline
                ((XSSFCell) wb.getSheet("Setup").getRow(7).getCell(1)).getCTCell().setV("EDITED-IN-0.2.0");
            try (OutputStream out = new FileOutputStream(to)) { wb.write(out); }
        }
    }
}
