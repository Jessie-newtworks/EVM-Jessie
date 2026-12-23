package org.evmtracker;

import com.zaxxer.sparsebits.SparseBitSet;
import org.apache.poi.ooxml.POIXMLDocument;
import org.apache.poi.ss.usermodel.Workbook;
import org.junit.Test;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import static org.junit.Assert.*;

/** Our SparseBitSet stands in for the library's: it must have every call Apache POI makes, and behave the same. */
public class SparseBitSetTest {
    private static final String NAME = "com/zaxxer/sparsebits/SparseBitSet";

    @Test public void hasEveryCallPoiMakes() throws Exception {
        Set<String> offered = new TreeSet<>();
        for (Method m : SparseBitSet.class.getMethods()) offered.add(m.getName() + descriptor(m.getParameterTypes(), m.getReturnType()));
        for (Constructor<?> c : SparseBitSet.class.getConstructors()) offered.add("<init>" + descriptor(c.getParameterTypes(), void.class));
        Set<String> needed = new TreeSet<>();
        for (Class<?> inJar : new Class<?>[]{Workbook.class, POIXMLDocument.class})
            try (JarFile jar = new JarFile(new File(inJar.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
                for (JarEntry e : Collections.list(jar.entries()))
                    if (e.getName().endsWith(".class")) try (DataInputStream in = new DataInputStream(jar.getInputStream(e))) { calls(in, needed); }
            }
        assertTrue("found POI's calls: " + needed, needed.contains("nextClearBit(I)I"));
        needed.removeAll(offered);
        assertEquals("calls POI makes that our class lacks", Collections.emptySet(), needed);
    }

    @Test public void behavesLikeASetOfBits() {
        SparseBitSet s = new SparseBitSet();
        assertTrue(s.isEmpty());
        s.set(1); s.set(2); s.set(5, 8);
        assertEquals(3, s.nextClearBit(1));
        assertEquals(5, s.nextSetBit(3));
        assertEquals(-1, s.nextSetBit(8));
        assertTrue(s.get(7));
        assertFalse(s.get(8));
        s.clear(1);
        assertEquals(1, s.nextClearBit(1));
        SparseBitSet other = new SparseBitSet(16);
        other.set(9);
        s.or(other);
        assertTrue(s.get(9));
        s.clear();
        assertTrue(s.isEmpty());
    }

    private static String descriptor(Class<?>[] params, Class<?> result) {
        return java.lang.invoke.MethodType.methodType(result, params).toMethodDescriptorString();
    }

    /** Reads a class file's constant pool and adds the SparseBitSet methods it refers to, as name + descriptor. */
    private static void calls(DataInputStream in, Set<String> to) throws IOException {
        in.readInt(); in.readInt();
        int n = in.readUnsignedShort();
        Object[] pool = new Object[n];
        for (int i = 1; i < n; i++) {
            int tag = in.readUnsignedByte();
            switch (tag) {
                case 1: pool[i] = in.readUTF(); break;
                case 3: case 4: in.readInt(); break;
                case 5: case 6: in.readLong(); i++; break;
                case 7: pool[i] = in.readUnsignedShort(); break;
                case 8: case 16: case 19: case 20: in.readUnsignedShort(); break;
                case 9: case 11: case 17: case 18: in.readInt(); break;
                case 10: pool[i] = new int[]{in.readUnsignedShort(), in.readUnsignedShort(), 0}; break;
                case 12: pool[i] = new int[]{in.readUnsignedShort(), in.readUnsignedShort()}; break;
                case 15: in.readUnsignedByte(); in.readUnsignedShort(); break;
                default: throw new IOException("unknown constant " + tag);
            }
        }
        for (Object o : pool) {
            if (!(o instanceof int[]) || ((int[]) o).length != 3) continue;
            int[] ref = (int[]) o;
            if (!NAME.equals(pool[(Integer) pool[ref[0]]])) continue;
            int[] nameType = (int[]) pool[ref[1]];
            to.add((String) pool[nameType[0]] + pool[nameType[1]]);
        }
    }
}
