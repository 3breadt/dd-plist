package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dd.plist.BinaryPropertyListParser;
import com.dd.plist.BinaryPropertyListWriter;
import com.dd.plist.NSArray;
import com.dd.plist.NSData;
import com.dd.plist.NSDictionary;
import com.dd.plist.NSObject;
import com.dd.plist.NSSet;
import com.dd.plist.NSString;
import com.dd.plist.PropertyListParser;
import com.dd.plist.XMLPropertyListParser;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@link BinaryPropertyListWriter} class.
 *
 * @author Daniel Dreibrodt
 */
public class BinaryPropertyListWriterTest {
  @Test
  public void write_canWriteBinaryPropertyList() throws Exception {
    NSObject x = XMLPropertyListParser.parse(new File("test-files/test1.plist"));

    // save and load as binary
    BinaryPropertyListWriter.write(x, new File("test-files/out-testBinary.plist"));
    NSObject y = PropertyListParser.parse(new File("test-files/out-testBinary.plist"));
    assertEquals(x, y);
  }

  /** The output is larger than the writer's buffer and has data objects around the buffer size. */
  @Test
  public void write_writesTheSameBytesToStreamAndArray() throws Exception {
    NSArray root = new NSArray(2000 + 6);
    for (int i = 0; i < 2000; i++) {
      root.setValue(
          i, new NSString(i % 3 == 0 ? "Zeichenkette \u00e4 \ud83d\ude00 " + i : "string " + i));
    }

    int[] dataLengths = {65535, 65536, 65537, 200000, 0, 300};
    for (int i = 0; i < dataLengths.length; i++) {
      byte[] data = new byte[dataLengths[i]];
      Arrays.fill(data, (byte) (i + 1));
      root.setValue(2000 + i, new NSData(data));
    }

    byte[] array = BinaryPropertyListWriter.writeToArray(root);
    ByteArrayOutputStream stream = new ByteArrayOutputStream();
    BinaryPropertyListWriter.write(root, stream);

    assertArrayEquals(array, stream.toByteArray());
    assertEquals(root, BinaryPropertyListParser.parse(array));
  }

  /** Equal containers are written separately, like CoreFoundation does; equal leaves are merged. */
  @Test
  public void write_mergesEqualLeavesButNotEqualContainers() throws Exception {
    NSArray root = new NSArray(new NSArray(new NSString("x")), new NSArray(new NSString("x")));

    byte[] bytes = BinaryPropertyListWriter.writeToArray(root);

    // root, two arrays, one string
    assertEquals(4, numberOfObjects(bytes));
    assertEquals(root, BinaryPropertyListParser.parse(bytes));
  }

  /**
   * A container that occurs many times in the tree is written once. Without that, this tree of 2^40
   * paths would never finish writing.
   */
  @Test
  public void write_writesASharedContainerOnce() throws Exception {
    NSArray level = new NSArray(new NSString("leaf"));
    for (int i = 0; i < 40; i++) {
      level = new NSArray(level, level);
    }

    byte[] bytes = BinaryPropertyListWriter.writeToArray(level);

    assertEquals(42, numberOfObjects(bytes));
  }

  /** Sets and the null object need version 1.0 of the binary format, which is not written yet. */
  @Test
  public void write_rejectsSetsAndNullValues() {
    NSDictionary nullValue = new NSDictionary();
    nullValue.getHashMap().put("key", null);
    NSObject[] roots = {
      new NSSet(new NSString("x")),
      new NSArray(new NSString("x"), new NSSet()),
      new NSArray(1),
      new NSArray(new NSString("x"), nullValue),
    };

    for (NSObject root : roots) {
      IOException ex =
          assertThrows(IOException.class, () -> BinaryPropertyListWriter.writeToArray(root));
      assertTrue(ex.getMessage().contains("v1.0"), ex.getMessage());
    }
  }

  private static long numberOfObjects(byte[] bytes) {
    return ByteBuffer.wrap(bytes, bytes.length - 24, 8).getLong();
  }

  @Test
  public void write_flushesTheGivenStream() throws Exception {
    ByteArrayOutputStream target = new ByteArrayOutputStream();
    BinaryPropertyListWriter.write(new NSString("text"), new BufferedOutputStream(target));

    assertEquals(new NSString("text"), BinaryPropertyListParser.parse(target.toByteArray()));
  }

  @Test
  public void write_rejectsStringsWithUnpairedSurrogates() {
    for (String text : new String[] {"a\ud83d", "\u00e4\ud83db", "\u00e4\ude00\ud83d", "\ude00"}) {
      assertThrows(
          IOException.class, () -> BinaryPropertyListWriter.writeToArray(new NSString(text)));
    }
  }
}
