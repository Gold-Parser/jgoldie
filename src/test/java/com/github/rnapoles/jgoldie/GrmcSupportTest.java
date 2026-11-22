package com.github.rnapoles.jgoldie;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.github.rnapoles.jgoldie.grmc.NumberedState;
import com.github.rnapoles.jgoldie.grmc.StateNumbering;
import com.github.rnapoles.jgoldie.grmc.ast.BuiltinCharSets;
import com.github.rnapoles.jgoldie.grmc.ast.NameTable;
import com.github.rnapoles.jgoldie.grmc.nfa.AnsiMapping;
import com.github.rnapoles.jgoldie.grmc.nfa.CaseInsensitiveMapping;
import com.github.rnapoles.jgoldie.grmc.nfa.CharacterMapping;
import com.github.rnapoles.jgoldie.grmc.nfa.EpsilonClosures;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaEdge;
import com.github.rnapoles.jgoldie.grmc.nfa.NfaState;
import com.github.rnapoles.jgoldie.model.CharSet;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GrmcSupportTest {

    // ---- CharSet operations used by the compiler --------------------------------------------------

    @Test
    void charSetMinusRemovesMembers() {
        CharSet letters = CharSet.ofRange('a', 'z');
        CharSet result = letters.minus(CharSet.of("aeiou"));
        assertFalse(result.matches('a'));
        assertTrue(result.matches('b'));
        assertFalse(result.matches('u'));
        assertTrue(result.matches('z'));
        assertEquals(21, result.size());
    }

    @Test
    void charSetMinusHandlesEdgesAndNoOverlap() {
        CharSet set = CharSet.ofRange(10, 20);
        assertEquals(set, set.minus(CharSet.EMPTY));
        assertEquals(set, set.minus(CharSet.ofRange(30, 40)));
        assertEquals(CharSet.EMPTY, set.minus(CharSet.ofRange(0, 100)));
        assertEquals(CharSet.ofRange(15, 20), set.minus(CharSet.ofRange(0, 14)));
        assertEquals(CharSet.ofRange(10, 14), set.minus(CharSet.ofRange(15, 100)));
        assertEquals(CharSet.ofCodePoints(10, 20), set.minus(CharSet.ofRange(11, 19)));
    }

    @Test
    void charSetSizeAndCodePoints() {
        CharSet set = CharSet.ofRange('0', '9').union(CharSet.of("x"));
        assertEquals(11, set.size());
        assertEquals("0123456789x", new String(set.toCodePoints(), 0, set.size()));
    }

    // ---- built-in sets -----------------------------------------------------------------------------

    @Test
    void builtinSetsHaveTheirDocumentedMembers() {
        NameTable<CharSet> sets = BuiltinCharSets.createTable();
        assertTrue(sets.get("Letter").matches('Q'));
        assertFalse(sets.get("Letter").matches('5'));
        assertTrue(sets.get("digit").matches('5'), "names are case-insensitive");
        assertTrue(sets.get("Whitespace").matches(0xA0));
        assertFalse(sets.get("Printable").matches(0x7F));
        assertTrue(sets.get("Printable").matches(0x7E));
        assertTrue(sets.get("All Whitespace").matches(0x3000));
        assertFalse(sets.get("Letter Extended").matches(0xD7));
        assertTrue(sets.get("Letter Extended").matches(0xE9));
        assertTrue(sets.get("Greek").matches(0x3B1));
    }

    @Test
    void eachCallGetsItsOwnModifiableTable() {
        NameTable<CharSet> first = BuiltinCharSets.createTable();
        first.put("Mine", CharSet.of("x"));
        assertFalse(BuiltinCharSets.createTable().contains("Mine"));
    }

    // ---- NameTable ---------------------------------------------------------------------------------

    @Test
    void nameTableIsCaseInsensitiveAndRemembersFirstSpelling() {
        NameTable<Integer> table = new NameTable<>();
        table.put("Hello", 1);
        table.put("HELLO", 2);
        assertEquals(1, table.size());
        assertEquals(Integer.valueOf(2), table.get("hello"));
        assertEquals("Hello", table.entries().get(0).name());
        assertTrue(table.contains("hELLO"));
        table.remove("hello");
        assertFalse(table.contains("Hello"));
    }

    @Test
    void nameTableIteratesInInsertionOrderOrSortedOnRequest() {
        NameTable<Integer> table = new NameTable<>();
        table.put("b", 1);
        table.put("A", 2);
        table.put("c", 3);
        assertEquals(List.of("b", "A", "c"), table.entries().stream().map(NameTable.Entry::name).toList());
        assertEquals(List.of("A", "b", "c"), table.sortedEntries().stream().map(NameTable.Entry::name).toList());
        assertEquals(List.of(1, 2, 3), table.values());
    }

    // ---- state numbering ---------------------------------------------------------------------------

    private static final class Node implements NumberedState<Node> {
        private final List<Node> next = new ArrayList<>();
        private int id = -1;

        @Override public int id() { return id; }
        @Override public void id(int id) { this.id = id; }
        @Override public Iterable<Node> successors() { return next; }
    }

    @Test
    void numberingIsDepthFirstPreOrder() {
        Node a = new Node();
        Node b = new Node();
        Node c = new Node();
        Node d = new Node();
        a.next.addAll(List.of(b, c));
        b.next.add(d);
        c.next.addAll(List.of(d, a));

        List<Node> ordered = StateNumbering.assign(a);
        assertEquals(List.of(a, b, d, c), ordered);
        assertEquals(List.of(0, 1, 2, 3), List.of(a.id(), b.id(), d.id(), c.id()));
    }

    @Test
    void numberingHandlesVeryLongChains() {
        Node first = new Node();
        Node last = first;
        for (int i = 0; i < 200_000; i++) {
            Node next = new Node();
            last.next.add(next);
            last = next;
        }
        assertEquals(200_001, StateNumbering.assign(first).size());
        assertEquals(200_000, last.id());
    }

    // ---- NFA pieces --------------------------------------------------------------------------------

    @Test
    void epsilonClosureFollowsOnlyEpsilonEdges() {
        NfaState a = new NfaState();
        NfaState b = new NfaState();
        NfaState c = new NfaState();
        NfaState d = new NfaState();
        a.addEdge(NfaEdge.epsilon(b));
        b.addEdge(NfaEdge.epsilon(c));
        b.addEdge(NfaEdge.on(d, 'x'));
        c.addEdge(NfaEdge.epsilon(a)); // a cycle
        List<NfaState> states = StateNumbering.assign(a);

        EpsilonClosures closures = new EpsilonClosures(states);
        assertEquals(List.of(a.id(), b.id(), c.id()).stream().sorted().toList(),
                java.util.Arrays.stream(closures.of(a.id())).boxed().toList());
        assertEquals(List.of(d.id()), java.util.Arrays.stream(closures.of(d.id())).boxed().toList());
        assertEquals(4, closures.ofAll(new int[] {a.id(), d.id()}).length);
    }

    @Test
    void caseMappingPairsLettersOnly() {
        CharacterMapping mapping = new CaseInsensitiveMapping();
        assertEquals('A', mapping.counterpart('a'));
        assertEquals('z', mapping.counterpart('Z'));
        assertEquals(CharacterMapping.NONE, mapping.counterpart('5'));
        assertEquals(CharacterMapping.NONE, mapping.counterpart('\u00DF')); // sharp s has no single upper-case form
    }

    @Test
    void ansiMappingPairsWindows1252WithUnicode() {
        CharacterMapping mapping = new AnsiMapping();
        assertEquals(0x20AC, mapping.counterpart(0x80));
        assertEquals(0x80, mapping.counterpart(0x20AC));
        assertEquals(0x2122, mapping.counterpart(0x99));
        assertEquals(CharacterMapping.NONE, mapping.counterpart('a'));
        assertEquals(CharacterMapping.NONE, mapping.counterpart(0x81)); // undefined in Windows-1252
    }

    @Test
    void applyingAMappingAddsCounterpartEdgesWithoutTouchingOthers() {
        NfaState start = new NfaState();
        NfaState end = new NfaState();
        start.addEdge(NfaEdge.on(end, 'a'));
        start.addEdge(NfaEdge.on(end, '1'));
        start.addEdge(NfaEdge.epsilon(end));

        new CaseInsensitiveMapping().applyTo(List.of(start, end));
        List<Integer> inputs = start.edges().stream().map(NfaEdge::input).toList();
        assertEquals(List.of((int) 'a', (int) '1', NfaEdge.EPSILON, (int) 'A'), inputs);
        assertTrue(end.edges().isEmpty());
    }
}
