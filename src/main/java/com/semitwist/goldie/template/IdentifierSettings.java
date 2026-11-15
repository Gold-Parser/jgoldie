package com.semitwist.goldie.template;

/** Everything that influences how identifiers are generated; usable as a cache key. */
record IdentifierSettings(IdCase idCase, String separator, String symbolPrefix, String rulePrefix) {}
