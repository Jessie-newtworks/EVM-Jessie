package org.evmtracker;

import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.evmtracker.calc.Engine;
import org.evmtracker.io.TemplateReader;
import org.evmtracker.io.TemplateWriter;
import org.evmtracker.model.Project;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;

/** Saving writes only the input cells: reading the saved file gives the same project and the same numbers. */
public class RoundTripTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();

    @Test
    public void saveAndReadBackGivesSameFigures() throws Exception {
        File src = new File("src/test/resources/golden/raw_CPFF-Completion.xlsx");
        File work = tmp.newFile("work.xlsx");
        Files.copy(src.toPath(), work.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Project p = TemplateReader.read(work);
        Engine before = Engine.run(p);
        // change something, as a person would in the weekly routine
        p.lines.get(0).cost[25] = 999999.0;
        p.topRisk[25] = "Changed in the app";
        File backups = tmp.newFolder("backups");
        TemplateWriter.save(p, work, backups);
        assertEquals(1, backups.listFiles().length);

        Project back = TemplateReader.read(work);
        assertEquals(999999.0, back.lines.get(0).cost[25], 0);
        assertEquals("Changed in the app", back.topRisk[25]);
        Engine after = Engine.run(back);
        assertEquals(25, after.timeline.lastRep);
        assertNotEquals(before.detail.g.num("B33"), after.detail.g.num("B33"), 1);
        // every Detail cell of a fresh read equals the engine run on the in-memory project
        Engine same = Engine.run(p);
        for (String k : same.detail.g.all().keySet())
            assertEquals(k, String.valueOf(same.detail.g.get(k)), String.valueOf(after.detail.g.get(k)));
        Workbook wb = WorkbookFactory.create(work, null, true);
        try {
            assertTrue(((org.apache.poi.xssf.usermodel.XSSFWorkbook) wb).getForceFormulaRecalculation());
            assertEquals("=IF(F6=\"Risk\",0,N(J6)+N(L6))", "=" + wb.getSheet("Lines").getRow(5).getCell(13).getCellFormula());
        } finally { wb.close(); }
    }
}
