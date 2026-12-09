package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dd.plist.NSArray;
import com.dd.plist.NSDictionary;
import com.dd.plist.NSNumber;
import com.dd.plist.NSObject;
import com.dd.plist.NSSet;
import com.dd.plist.NSString;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@link NSSet} class.
 *
 * @author Daniel Dreibrodt
 */
public class NSSetTest {
  /** Nulls passed to the constructor must be stored the same way {@link NSSet#addObject} does. */
  @Test
  public void init_arrayContainingNull_treatsNullLikeAddObject() {
    NSSet set = new NSSet(new NSString("a"), null);

    assertTrue(set.containsObject(null));
    set.addObject(null);
    assertEquals(2, set.count());
    assertEquals(new NSSet(new NSString("a"), null), set);
  }

  @Test
  public void addObject_null_doesNotThrow() {
    NSSet set = new NSSet();
    assertDoesNotThrow(() -> set.addObject(null));
  }

  @Test
  public void anyObject_onlyObjectIsNull_returnsNull() {
    NSSet set = new NSSet();
    set.addObject(null);

    assertNull(set.anyObject());
  }

  @Test
  public void allObjects_setContainsNullObject_returnsArrayWithNull() {
    NSSet set = new NSSet();
    set.addObject(null);

    assertNull(set.allObjects()[0]);
  }

  /** Nested containers only contribute their size to an element's hash, so all of these collide. */
  @Test
  public void addObject_manyElementsWithEqualHashes_keepsDistinctElementsOnly() {
    int count = 20000;
    NSSet set = new NSSet();
    for (int round = 0; round < 2; round++) {
      for (int i = 0; i < count; i++) {
        set.addObject(new NSArray(new NSArray(new NSNumber(i))));
      }
    }

    assertEquals(count, set.count());
    for (int i = 0; i < count; i++) {
      assertTrue(set.containsObject(new NSArray(new NSArray(new NSNumber(i)))));
    }
  }

  /**
   * These arrays all have the same hash as set elements, so the set tells them apart by comparing
   * them. Null values have to compare the same way in both directions for that to work.
   */
  @Test
  public void addObject_elementsWithEqualHashesContainingNull_keepsDistinctElementsOnly() {
    // Every array of one to four elements that are each null, an empty array or an empty dictionary
    List<int[]> shapes = new ArrayList<>();
    for (int length = 1; length <= 4; length++) {
      for (int code = 0; code < Math.pow(3, length); code++) {
        shapes.add(new int[] {length, code});
      }
    }

    Random random = new Random(1);
    for (int run = 0; run < 20; run++) {
      Collections.shuffle(shapes, random);
      NSSet set = new NSSet();
      for (int round = 0; round < 2; round++) {
        for (int[] shape : shapes) {
          set.addObject(arrayOfNullsAndEmptyContainers(shape[0], shape[1]));
        }
      }

      assertEquals(shapes.size(), set.count());
      for (int[] shape : shapes) {
        assertTrue(set.containsObject(arrayOfNullsAndEmptyContainers(shape[0], shape[1])));
      }
    }
  }

  private static NSArray arrayOfNullsAndEmptyContainers(int length, int code) {
    NSObject[] elements = new NSObject[length];
    for (int i = 0; i < length; i++, code /= 3) {
      elements[i] = code % 3 == 0 ? null : code % 3 == 1 ? new NSArray() : new NSDictionary();
    }

    return new NSArray(elements);
  }

  @Test
  public void addObject_nullTwiceToOrderedSetWithArrays_keepsOneNull() {
    NSSet set = new NSSet(true);
    set.addObject(null);
    set.addObject(new NSArray(new NSNumber(1)));
    set.addObject(new NSArray(new NSNumber(1), new NSNumber(2)));
    set.addObject(null);

    assertEquals(3, set.count());
  }

  /**
   * The strings all have the same hash code. The set must not compare a new one with every string
   * that it already contains, which takes far longer than the timeout for this many.
   */
  @Test
  public void addObject_manyStringsWithEqualHashCodes_doesNotCompareEachWithAllOthers() {
    int count = 1 << 16;
    NSSet set = new NSSet();
    assertTimeoutPreemptively(
        Duration.ofSeconds(5),
        () -> {
          for (int i = 0; i < count; i++) {
            set.addObject(stringWithCollidingHashCode(i));
          }
        });

    assertEquals(count, set.count());
  }

  /** "Aa" and "BB" have the same hash code, and so do all strings made of 16 of them. */
  private static NSString stringWithCollidingHashCode(int index) {
    StringBuilder builder = new StringBuilder();
    for (int bit = 0; bit < 16; bit++) {
      builder.append((index >> bit & 1) == 0 ? "Aa" : "BB");
    }

    return new NSString(builder.toString());
  }

  /** An array, a dictionary and a set that each contain another array, dictionary or set. */
  private static NSObject[] containerElements() {
    NSDictionary dictionary = new NSDictionary();
    dictionary.put("key", new NSArray(new NSString("value")));
    return new NSObject[] {
      new NSArray(new NSNumber(1), new NSArray(new NSNumber(2))),
      dictionary,
      new NSSet(new NSString("nested"), new NSSet(new NSNumber(3)))
    };
  }

  @Test
  public void addObject_equalContainerElements_keepsOneOfEach() {
    NSSet set = new NSSet(containerElements());
    for (NSObject element : containerElements()) {
      set.addObject(element);
    }

    assertEquals(3, set.count());
    assertEquals(new NSSet(containerElements()), set);
    assertEquals(new NSSet(containerElements()).hashCode(), set.hashCode());
  }

  @Test
  public void removeObject_equalContainerElement_removesIt() {
    NSSet set = new NSSet(containerElements());
    for (NSObject element : containerElements()) {
      assertTrue(set.containsObject(element));
      set.removeObject(element);
      assertFalse(set.containsObject(element));
    }

    assertEquals(0, set.count());
  }

  @Test
  public void member_equalContainerElement_returnsElementOfSet() {
    NSObject[] elements = containerElements();
    NSSet set = new NSSet(elements);

    NSObject[] equalElements = containerElements();
    for (int i = 0; i < elements.length; i++) {
      assertSame(elements[i], set.member(equalElements[i]));
    }

    assertNull(set.member(new NSArray(new NSNumber(1))));
  }

  @Test
  public void isSubsetOfSetAndIntersectsSet_containerElements_matchEqualElements() {
    NSObject[] elements = containerElements();
    NSSet all = new NSSet(containerElements());
    NSSet some = new NSSet(elements[1], elements[2]);
    NSSet other = new NSSet(new NSArray(new NSNumber(1)), new NSDictionary());

    assertTrue(some.isSubsetOfSet(all));
    assertFalse(all.isSubsetOfSet(some));
    assertTrue(all.intersectsSet(some));
    assertFalse(all.intersectsSet(other));
  }

  @Test
  public void objectIterator_setContainsNull_returnsElementsInInsertionOrder() {
    NSString string = new NSString("a");
    Iterator<NSObject> iterator = new NSSet(string, null).objectIterator();

    assertSame(string, iterator.next());
    assertNull(iterator.next());
    assertFalse(iterator.hasNext());
  }

  @Test
  public void clone_containerElements_returnsEqualSetWithClonedElements() {
    NSSet set = new NSSet(containerElements());
    NSSet clone = set.clone();

    assertEquals(set, clone);
    assertNotSame(set.anyObject(), clone.anyObject());
  }

  @Test
  public void init_orderedSetOfDictionariesWithDifferentKeys_ordersByKey() {
    NSDictionary a = new NSDictionary();
    a.put("a", 1);
    NSDictionary b = new NSDictionary();
    b.put("b", 1);

    NSSet set = new NSSet(true, b, a);

    assertEquals(2, set.count());
    assertEquals(a, set.allObjects()[0]);
    assertTrue(a.compareTo(b) < 0);
    assertTrue(b.compareTo(a) > 0);
  }
}
