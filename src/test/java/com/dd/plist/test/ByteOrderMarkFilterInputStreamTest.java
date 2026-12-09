package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** Tests the package-private {@code ByteOrderMarkFilterInputStream}. */
public class ByteOrderMarkFilterInputStreamTest {
  private static final byte[] CONTENT = "<plist/>".getBytes(StandardCharsets.US_ASCII);

  private static final byte[][] BYTE_ORDER_MARKS = {
    {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF},
    {(byte) 0xFE, (byte) 0xFF},
    {(byte) 0xFF, (byte) 0xFE},
    {0x00, 0x00, (byte) 0xFE, (byte) 0xFF},
    {(byte) 0xFF, (byte) 0xFE, 0x00, 0x00},
  };

  /** Inputs without a byte order mark, most of which start like one. */
  private static final byte[][] INPUTS_WITHOUT_BYTE_ORDER_MARK = {
    {},
    CONTENT,
    {0x00, 0x3C, 0x00, 0x3F},
    {0x00, 0x00, 0x00, 0x3C},
    {0x00, 0x00, (byte) 0xFE, 0x3C, 0x3F},
    {(byte) 0xEF, (byte) 0xBB, 0x3C},
    {(byte) 0xEF, (byte) 0xBB},
    {(byte) 0xFF, 0x3C},
    {(byte) 0xFF},
  };

  @Test
  public void read_removesByteOrderMarkForAnyMixOfSingleAndBulkReads() throws Exception {
    for (byte[] bom : BYTE_ORDER_MARKS) {
      for (int singleReads = 0; singleReads <= CONTENT.length; singleReads++) {
        assertArrayEquals(CONTENT, readAll(withContent(bom), singleReads));
      }

      assertArrayEquals(new byte[0], readAll(bom, 0));
    }
  }

  @Test
  public void read_keepsBytesThatOnlyLookLikeTheStartOfAByteOrderMark() throws Exception {
    for (byte[] input : INPUTS_WITHOUT_BYTE_ORDER_MARK) {
      for (int singleReads = 0; singleReads <= input.length; singleReads++) {
        assertArrayEquals(input, readAll(input, singleReads));
      }
    }
  }

  @Test
  public void available_countsTheBytesThatReadReturns() throws Exception {
    for (byte[] bom : BYTE_ORDER_MARKS) {
      assertAvailableMatchesRead(withContent(bom), CONTENT.length);
    }

    for (byte[] input : INPUTS_WITHOUT_BYTE_ORDER_MARK) {
      assertAvailableMatchesRead(input, input.length);
    }
  }

  private static void assertAvailableMatchesRead(byte[] input, int filteredLength)
      throws Exception {
    try (InputStream in = filter(input)) {
      // Before the first read it is not known whether the input starts with a byte order mark
      assertTrue(in.available() <= filteredLength);
      for (int remaining = filteredLength - 1; remaining >= 0; remaining--) {
        in.read();
        assertEquals(remaining, in.available());
      }
    }
  }

  private static byte[] withContent(byte[] bom) {
    byte[] input = new byte[bom.length + CONTENT.length];
    System.arraycopy(bom, 0, input, 0, bom.length);
    System.arraycopy(CONTENT, 0, input, bom.length, CONTENT.length);
    return input;
  }

  private static InputStream filter(byte[] input) throws Exception {
    Constructor<?> constructor =
        Class.forName("com.dd.plist.ByteOrderMarkFilterInputStream")
            .getDeclaredConstructor(InputStream.class, boolean.class);
    constructor.setAccessible(true);
    return (InputStream) constructor.newInstance(new ByteArrayInputStream(input), true);
  }

  /** Reads the filtered input, the first {@code singleReads} bytes one by one, the rest in bulk. */
  private static byte[] readAll(byte[] input, int singleReads) throws Exception {
    ByteArrayOutputStream result = new ByteArrayOutputStream();
    try (InputStream in = filter(input)) {
      for (int i = 0; i < singleReads; i++) {
        int b = in.read();
        if (b == -1) {
          return result.toByteArray();
        }

        result.write(b);
      }

      byte[] buffer = new byte[3];
      int count;
      while ((count = in.read(buffer, 0, buffer.length)) != -1) {
        result.write(buffer, 0, count);
      }
    }

    return result.toByteArray();
  }
}
