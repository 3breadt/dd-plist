package com.dd.plist.test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;

import com.dd.plist.BinaryPropertyListParser;
import com.dd.plist.BinaryPropertyListWriter;
import com.dd.plist.NSDictionary;
import com.dd.plist.NSNumber;
import com.dd.plist.NSSet;
import com.dd.plist.PropertyListParser;
import java.io.ByteArrayOutputStream;
import java.io.File;
import org.junit.jupiter.api.Test;

/**
 * Tests for the {@link NSNumber} class.
 *
 * @author Daniel Dreibrodt
 */
public class NSNumberTest {
  /**
   * Negative integers, both long extremes and negative/large reals must decode to the same values
   * from XML and from the binary format, where 8-byte integers are signed.
   */
  @Test
  public void parse_decodesNumberExtremesIdenticallyFromXmlAndBinary() throws Exception {
    NSDictionary xml =
        (NSDictionary)
            PropertyListParser.parse(new File("test-files/test-number-extremes-xml.plist"));
    NSDictionary binary =
        (NSDictionary)
            PropertyListParser.parse(new File("test-files/test-number-extremes-binary.plist"));

    assertEquals(-1234L, ((NSNumber) xml.get("number")).longValue());
    assertEquals(Long.MAX_VALUE, ((NSNumber) xml.get("number2")).longValue());
    assertEquals(-3.12312423423, ((NSNumber) xml.get("number3")).doubleValue());
    assertEquals(Long.MIN_VALUE, ((NSNumber) xml.get("number4")).longValue());
    assertEquals(2.352535353543534e+19, ((NSNumber) xml.get("number5")).doubleValue());
    assertEquals(-999992312312312.2, ((NSNumber) xml.get("number6")).doubleValue());
    assertEquals(xml, binary);
  }

  /** A hexadecimal integer can contain the digit e, which otherwise marks a real number. */
  @Test
  public void init_textDecidesBetweenIntegerAndReal() {
    assertEquals(new NSNumber(5), new NSNumber("5"));
    assertEquals(new NSNumber(-5), new NSNumber("-5"));
    assertEquals(new NSNumber(0x1E), new NSNumber("0x1E"));
    assertEquals(new NSNumber(0xe1), new NSNumber("0xe1"));
    assertEquals(new NSNumber(5.0), new NSNumber("5.0"));
    assertEquals(new NSNumber(1000.0), new NSNumber("1e3"));
    assertEquals(new NSNumber(1000.0), new NSNumber("1E3"));
    assertEquals(new NSNumber(5.0), new NSNumber("5d"));
    assertEquals(new NSNumber(8.0), new NSNumber("0x1p3"));
    assertEquals(new NSNumber(9.223372036854775808E18), new NSNumber("9223372036854775808"));
    assertThrows(IllegalArgumentException.class, () -> new NSNumber("1.5.2"));
    assertThrows(IllegalArgumentException.class, () -> new NSNumber("e"));
  }

  @Test
  public void init_canHandleNaNString() {
    NSNumber nan = new NSNumber("nan");
    assertTrue(Double.isNaN(nan.doubleValue()));
  }

  @Test
  public void init_canHandleNaNDouble() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertTrue(Double.isNaN(nan.doubleValue()));
  }

  @Test
  public void init_canHandleNaNFloat() {
    NSNumber nan = new NSNumber(Float.NaN);
    assertTrue(Double.isNaN(nan.doubleValue()));
  }

  @Test
  public void intValue_throwsIllegalStateExceptionForNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertThrows(IllegalStateException.class, nan::intValue);
  }

  @Test
  public void longValue_throwsIllegalStateExceptionForNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertThrows(IllegalStateException.class, nan::longValue);
  }

  @Test
  public void floatValue_canHandleNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertTrue(Float.isNaN(nan.floatValue()));
  }

  @Test
  public void stringValue_canHandleNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertEquals("nan", nan.stringValue());
  }

  @Test
  public void toXML_canHandleNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertThat(nan.toXMLPropertyList(), containsString("<real>nan</real>"));
  }

  @Test
  public void toString_canHandleNaN() {
    NSNumber nan = new NSNumber(Double.NaN);
    assertEquals("nan", nan.toString());
  }

  @Test
  public void toBinary_canHandleNaN() throws Exception {
    NSDictionary dict = new NSDictionary();
    dict.put("NaN", new NSNumber(Double.NaN));

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      BinaryPropertyListWriter.write(dict, out);
    } finally {
      out.close();
    }

    NSDictionary parsedDict = (NSDictionary) BinaryPropertyListParser.parse(out.toByteArray());
    NSNumber parsedNan = (NSNumber) parsedDict.get("NaN");
    assertTrue(Double.isNaN(parsedNan.doubleValue()));
  }

  @Test
  public void init_canHandlePositiveInfinityString() {
    NSNumber inf = new NSNumber("+infinity");
    assertEquals(Double.POSITIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void init_canHandlePositiveInfinityDouble() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertEquals(Double.POSITIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void init_canHandlePositiveInfinityFloat() {
    NSNumber inf = new NSNumber(Float.POSITIVE_INFINITY);
    assertEquals(Double.POSITIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void intValue_throwsIllegalStateExceptionForPositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertThrows(IllegalStateException.class, inf::intValue);
  }

  @Test
  public void longValue_throwsIllegalStateExceptionForPositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertThrows(IllegalStateException.class, inf::longValue);
  }

  @Test
  public void floatValue_canHandlePositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertEquals(Float.POSITIVE_INFINITY, inf.floatValue());
  }

  @Test
  public void stringValue_canHandlePositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertEquals("+infinity", inf.stringValue());
  }

  @Test
  public void toXml_canHandlePositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertThat(inf.toXMLPropertyList(), containsString("<real>+infinity</real>"));
  }

  @Test
  public void toString_canHandlePositiveInfinity() {
    NSNumber inf = new NSNumber(Double.POSITIVE_INFINITY);
    assertEquals("+infinity", inf.toString());
  }

  @Test
  public void toBinary_canHandlePositiveInfinity() throws Exception {
    NSDictionary dict = new NSDictionary();
    dict.put("inf", new NSNumber(Double.POSITIVE_INFINITY));

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      BinaryPropertyListWriter.write(dict, out);
    } finally {
      out.close();
    }

    NSDictionary parsedDict = (NSDictionary) BinaryPropertyListParser.parse(out.toByteArray());
    NSNumber parsedPositiveInfinity = (NSNumber) parsedDict.get("inf");
    assertEquals(Double.POSITIVE_INFINITY, parsedPositiveInfinity.doubleValue());
  }

  @Test
  public void init_canHandleNegativeInfinityString() {
    NSNumber inf = new NSNumber("-infinity");
    assertEquals(Double.NEGATIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void init_canHandleNegativeInfinityDouble() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertEquals(Double.NEGATIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void init_canHandleNegativeInfinityFloat() {
    NSNumber inf = new NSNumber(Float.NEGATIVE_INFINITY);
    assertEquals(Double.NEGATIVE_INFINITY, inf.doubleValue());
  }

  @Test
  public void intValue_throwsIllegalStateExceptionForNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertThrows(IllegalStateException.class, inf::intValue);
  }

  @Test
  public void longValue_throwsIllegalStateExceptionForNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertThrows(IllegalStateException.class, inf::longValue);
  }

  @Test
  public void floatValue_canHandleNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertEquals(Float.NEGATIVE_INFINITY, inf.floatValue());
  }

  @Test
  public void stringValue_canHandleNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertEquals("-infinity", inf.stringValue());
  }

  @Test
  public void toXml_canHandleNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertThat(inf.toXMLPropertyList(), containsString("<real>-infinity</real>"));
  }

  @Test
  public void toString_canHandleNegativeInfinity() {
    NSNumber inf = new NSNumber(Double.NEGATIVE_INFINITY);
    assertEquals("-infinity", inf.toString());
  }

  @Test
  public void toBinary_canHandleNegativeInfinity() throws Exception {
    NSDictionary dict = new NSDictionary();
    dict.put("inf", new NSNumber(Double.NEGATIVE_INFINITY));

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try {
      BinaryPropertyListWriter.write(dict, out);
    } finally {
      out.close();
    }

    NSDictionary parsedDict = (NSDictionary) BinaryPropertyListParser.parse(out.toByteArray());
    NSNumber parsedNegativeInfinity = (NSNumber) parsedDict.get("inf");
    assertEquals(Double.NEGATIVE_INFINITY, parsedNegativeInfinity.doubleValue());
  }

  private static NSNumber binaryRoundTrip(NSNumber number) throws Exception {
    return (NSNumber) BinaryPropertyListParser.parse(BinaryPropertyListWriter.writeToArray(number));
  }

  /**
   * Like -[NSNumber longValue], real numbers are truncated towards zero, however they are created.
   */
  @Test
  public void longValue_truncatesRealNumbers() throws Exception {
    double[] values = {1.5, 2.7, -1.5, -2.7, 0.4};
    long[] expected = {1, 2, -1, -2, 0};
    for (int i = 0; i < values.length; i++) {
      assertEquals(expected[i], new NSNumber(values[i]).longValue());
      assertEquals(expected[i], new NSNumber(String.valueOf(values[i])).longValue());
      assertEquals(expected[i], binaryRoundTrip(new NSNumber(values[i])).longValue());
      assertEquals((int) expected[i], binaryRoundTrip(new NSNumber(values[i])).intValue());
    }
  }

  @Test
  public void equals_realNumbersAreEqualRegardlessOfOrigin() throws Exception {
    NSNumber number = new NSNumber(1.5);
    NSNumber parsed = binaryRoundTrip(number);
    assertEquals(number, parsed);
    assertEquals(number.hashCode(), parsed.hashCode());
    assertEquals(parsed, parsed.clone());
    assertEquals(number, new NSNumber("1.5"));
  }

  @Test
  public void equals_comparesRealNumbersLikeDouble() {
    assertEquals(new NSNumber(Double.NaN), new NSNumber(Double.NaN));
    assertEquals(new NSNumber(Double.NaN).hashCode(), new NSNumber(Double.NaN).hashCode());
    assertNotEquals(new NSNumber(0.0), new NSNumber(-0.0));
  }

  @Test
  public void equals_numbersOfDifferentTypesAreNotEqual() {
    assertNotEquals(new NSNumber(1), new NSNumber(1.0));
    assertNotEquals(new NSNumber(1), new NSNumber(true));
    assertNotEquals(new NSNumber(1.0), new NSNumber(true));
    assertEquals(new NSNumber(1), new NSNumber(1L));
  }

  /** Only equal numbers compare as equal, so that ordered sets and hash sets keep distinct ones. */
  @Test
  public void compareTo_distinctNumbersWithEqualDoubleValues_areNotEqual() {
    NSNumber big = new NSNumber(1L << 53);
    NSNumber bigger = new NSNumber((1L << 53) + 1);
    assertTrue(big.compareTo(bigger) < 0);
    assertTrue(bigger.compareTo(big) > 0);
    assertTrue(new NSNumber(1).compareTo(new NSNumber(1.0)) < 0);
    assertTrue(new NSNumber(1.0).compareTo(new NSNumber(true)) < 0);
    assertEquals(0, new NSNumber(1).compareTo(new NSNumber(1L)));
    assertEquals(2, new NSSet(true, big, bigger).count());
  }

  @Test
  public void compareTo_realNumbers_comparesLikeDouble() {
    assertOrdered(new NSNumber(1.5), new NSNumber(2.5));
    assertOrdered(new NSNumber(-0.0), new NSNumber(0.0));
    assertEquals(0, new NSNumber(Double.NaN).compareTo(new NSNumber(Double.NaN)));
    assertOrdered(new NSNumber(Double.POSITIVE_INFINITY), new NSNumber(Double.NaN));
    assertOrdered(new NSNumber(Long.MAX_VALUE), new NSNumber(Double.NaN));
  }

  @Test
  public void compareTo_numbersOfDifferentTypesWithDifferentValues_ordersByValue() {
    assertOrdered(new NSNumber(1), new NSNumber(2.5));
    assertOrdered(new NSNumber(2.5), new NSNumber(3));
    assertOrdered(new NSNumber(true), new NSNumber(2));
    assertOrdered(new NSNumber(false), new NSNumber(0.5));
  }

  @Test
  public void compareTo_numbersOfDifferentTypesWithEqualDoubleValues_ordersByType() {
    assertOrdered(new NSNumber(1), new NSNumber(true));

    // The integer is compared as the double value 2^53 that it rounds to, so it is not greater
    assertOrdered(new NSNumber((1L << 53) + 1), new NSNumber((double) (1L << 53)));
  }

  private static void assertOrdered(NSNumber smaller, NSNumber greater) {
    assertTrue(smaller.compareTo(greater) < 0);
    assertTrue(greater.compareTo(smaller) > 0);
  }
}
