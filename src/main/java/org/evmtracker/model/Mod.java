package org.evmtracker.model;

/** One row of the Mods sheet. */
public class Mod {
    public static final String[] TYPES = {"Funding allotment", "Est cost / ceiling / price increase",
            "Est cost increase (no fee)", "Fee increase", "LOE hours increase", "PoP extension", "Administrative"};
    public Double date;     // A
    public String ref;      // B
    public String type;     // C
    public Object clin;     // D
    public Double amount;   // E
    public String crNo;     // F
    public String notes;    // G
}
