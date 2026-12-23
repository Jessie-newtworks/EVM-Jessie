package com.zaxxer.sparsebits;

import java.util.BitSet;

/**
 * Written for this app; not the SparseBitSet library. Apache POI refers to a class of this name (PowerPoint export
 * fails without it), so this one offers just the calls POI makes and passes them to Java's own BitSet. The library
 * itself is excluded in pom.xml. When updating POI, check that it needs no other calls: SparseBitSetTest does so.
 */
public class SparseBitSet {
    private final BitSet bits;
    public SparseBitSet() { bits = new BitSet(); }
    public SparseBitSet(int size) { bits = new BitSet(size); }
    public void set(int i) { bits.set(i); }
    public void set(int from, int to) { bits.set(from, to); }
    public void clear(int i) { bits.clear(i); }
    public void clear() { bits.clear(); }
    public boolean get(int i) { return bits.get(i); }
    public boolean isEmpty() { return bits.isEmpty(); }
    public int nextSetBit(int i) { return bits.nextSetBit(i); }
    public int nextClearBit(int i) { return bits.nextClearBit(i); }
    public void or(SparseBitSet o) { bits.or(o.bits); }
}
