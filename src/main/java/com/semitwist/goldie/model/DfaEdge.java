package com.semitwist.goldie.model;

/** A DFA transition taken when the next character belongs to the given character set. */
public record DfaEdge(int charSetIndex, int targetStateIndex) {}
