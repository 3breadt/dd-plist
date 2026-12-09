package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dd.plist.NSDictionary;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@link NSDictionary} class.
 *
 * @author Daniel Dreibrodt
 */
public class NSDictionaryTest {
  /** The number of entries decides first, even where the keys alone would order the other way. */
  @Test
  public void compareTo_differentNumberOfEntries_ordersByNumberOfEntries() {
    NSDictionary one = new NSDictionary();
    one.put("z", 1);
    NSDictionary two = new NSDictionary();
    two.put("a", 1);
    two.put("b", 1);

    assertTrue(one.compareTo(two) < 0);
    assertTrue(two.compareTo(one) > 0);
  }

  /** The values are compared in the order of the sorted keys, not in the order of insertion. */
  @Test
  public void compareTo_sameKeysWithDifferentValues_ordersByValuesOfSortedKeys() {
    NSDictionary greater = new NSDictionary();
    greater.put("b", 1);
    greater.put("a", 2);
    NSDictionary smaller = new NSDictionary();
    smaller.put("a", 1);
    smaller.put("b", 2);

    assertTrue(greater.compareTo(smaller) > 0);
    assertTrue(smaller.compareTo(greater) < 0);
  }

  @Test
  public void compareTo_equalDictionariesWithDifferentInsertionOrder_returnsZero() {
    NSDictionary dictionary = new NSDictionary();
    dictionary.put("a", 1);
    dictionary.put("b", 2);
    NSDictionary reversed = new NSDictionary();
    reversed.put("b", 2);
    reversed.put("a", 1);

    assertEquals(0, dictionary.compareTo(reversed));
    assertEquals(0, reversed.compareTo(dictionary));
    assertEquals(dictionary, reversed);
  }
}
