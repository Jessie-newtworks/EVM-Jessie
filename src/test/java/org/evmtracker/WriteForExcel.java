package org.evmtracker;

import org.evmtracker.io.TemplateReader;
import org.evmtracker.io.TemplateWriter;
import org.evmtracker.model.Project;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Developer aid: edits a sample through the writer so LibreOffice can recalculate it as a golden file. */
public class WriteForExcel {
    public static void main(String[] a) throws Exception {
        File src = new File(a[0]), dst = new File(a[1]);
        Files.copy(src.toPath(), dst.toPath(), StandardCopyOption.REPLACE_EXISTING);
        Project p = TemplateReader.read(dst);
        p.lines.get(0).hours[25] = 2500.0;
        p.lines.get(0).cost[25] = 245000.0;
        p.lines.get(1).progress[25] = 0.9;
        p.openCommitments[25] = 15000.0;
        p.topRisk[25] = "Edited in the desktop app";
        p.lines.get(2).typedEtc = 70000.0;
        p.lines.get(3).toGo[30] = 9999.0;
        org.evmtracker.model.Mod m = new org.evmtracker.model.Mod();
        m.date = 46380.0; m.ref = "P00005"; m.type = "Funding allotment"; m.clin = "0002"; m.amount = 100000.0;
        p.mods.add(m);
        p.reserveFactor = 0.04;
        p.lines.get(4).growthBudget = 5000.0;
        TemplateWriter.save(p, dst, null);
    }
}
