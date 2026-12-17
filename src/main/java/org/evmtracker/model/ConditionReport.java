package org.evmtracker.model;

/** One row of CR_Log. */
public class ConditionReport {
    public static final String[] TAGS = {"Info only", "Cost impact", "Cost impact (no fee)"};
    public static final String[] STATUSES = {"Identified", "Submitted", "Approved", "Rejected", "Withdrawn", "Closed - info only"};
    public String crNo;            // A
    public Double identified;      // B
    public String unit;            // C
    public Object clin;            // D
    public String code;            // E
    public String description;     // F
    public String tag;             // G
    public Double estimate;        // H
    public String status;          // I
    public String rccNo;           // J
    public Double submitted;       // K
    public String modNo;           // L
    public Double approvedAmount;  // M
    public Double approved;        // N
    public Double rejected;        // O
    public String notes;           // P
}
