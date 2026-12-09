package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.*;

import com.dd.plist.BinaryPropertyListParser;
import com.dd.plist.BinaryPropertyListWriter;
import com.dd.plist.NSArray;
import com.dd.plist.NSDate;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Locale;
import java.util.Random;
import org.junit.jupiter.api.Test;

public class NSDateTest {
  private static final long EPOCH = 978307200000L;

  private static NSDate binaryRoundTrip(NSDate date) throws Exception {
    return (NSDate) BinaryPropertyListParser.parse(BinaryPropertyListWriter.writeToArray(date));
  }

  @Test
  public void testTimeIntervalConstructor() {
    assertEquals(EPOCH + 1001, new NSDate(1.001).getDate().getTime());
    assertEquals(EPOCH - 1001, new NSDate(-1.001).getDate().getTime());
    assertEquals(EPOCH + 1, new NSDate(0.0006).getDate().getTime());
    assertEquals(EPOCH - 1, new NSDate(-0.0006).getDate().getTime());
    assertEquals(0.0006, new NSDate(0.0006).getTimeIntervalSinceReferenceDate());
  }

  @Test
  public void testTimeIntervalFromDate() {
    assertEquals(1.001, new NSDate(new Date(EPOCH + 1001)).getTimeIntervalSinceReferenceDate());
    assertEquals(-1.001, new NSDate(new Date(EPOCH - 1001)).getTimeIntervalSinceReferenceDate());
  }

  @Test
  public void testNonFiniteTimeIntervals() throws Exception {
    assertEquals(EPOCH, new NSDate(Double.NaN).getDate().getTime());
    assertEquals(Long.MAX_VALUE, new NSDate(Double.POSITIVE_INFINITY).getDate().getTime());
    assertTrue(new NSDate(Double.NEGATIVE_INFINITY).getDate().getTime() < 0);
    assertTrue(new NSDate(1e300).getDate().getTime() > 0);

    for (double value :
        new double[] {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 1e300}) {
      assertEquals(
          Double.doubleToRawLongBits(value),
          Double.doubleToRawLongBits(
              binaryRoundTrip(new NSDate(value)).getTimeIntervalSinceReferenceDate()));
    }
  }

  @Test
  public void testBinaryRoundTripIsLossless() throws Exception {
    double[] values = {0.0, -0.0, 0.0006, -0.0006, 1e-9, 123456789.123456789, -987654321.987654};
    for (double value : values) {
      NSDate decoded = binaryRoundTrip(new NSDate(value));
      assertEquals(
          Double.doubleToRawLongBits(value),
          Double.doubleToRawLongBits(decoded.getTimeIntervalSinceReferenceDate()));
      assertEquals(new NSDate(value), decoded);
    }
  }

  @Test
  public void testDateBinaryRoundTripPreservesMilliseconds() throws Exception {
    Random random = new Random(106);
    for (int i = 0; i < 10000; i++) {
      // dates within roughly 1000 years of the reference date
      long millis = EPOCH + (long) ((random.nextDouble() * 2 - 1) * 3.2e13);
      assertEquals(millis, binaryRoundTrip(new NSDate(new Date(millis))).getDate().getTime());
    }
  }

  @Test
  public void testEqualityUsesTimeInterval() {
    NSDate a = new NSDate(0.0006);
    NSDate b = new NSDate(0.0007);
    assertEquals(a.getDate(), b.getDate());
    assertNotEquals(a, b);
    assertTrue(a.compareTo(b) < 0);
    assertTrue(b.compareTo(a) > 0);

    assertEquals(new NSDate(new Date(EPOCH + 1)), new NSDate(0.001));
    assertEquals(new NSDate(new Date(EPOCH + 1)).hashCode(), new NSDate(0.001).hashCode());
    assertEquals(0, new NSDate(new Date(EPOCH + 1)).compareTo(new NSDate(0.001)));

    assertEquals(new NSDate(Double.NaN), new NSDate(Double.NaN));
    assertNotEquals(new NSDate(0.0), new NSDate(-0.0));
    assertNotEquals(0, new NSDate(0.0).compareTo(new NSDate(-0.0)));
  }

  @Test
  public void testBinaryWriterKeepsDatesDifferingBelowOneMillisecond() throws Exception {
    NSArray array = new NSArray(new NSDate(0.0006), new NSDate(0.0007));
    NSArray decoded =
        (NSArray) BinaryPropertyListParser.parse(BinaryPropertyListWriter.writeToArray(array));
    assertEquals(0.0006, ((NSDate) decoded.objectAtIndex(0)).getTimeIntervalSinceReferenceDate());
    assertEquals(0.0007, ((NSDate) decoded.objectAtIndex(1)).getTimeIntervalSinceReferenceDate());
  }

  @Test
  public void testModifiedDateIsUsed() throws Exception {
    NSDate date = new NSDate(0.0006);
    date.getDate().setTime(EPOCH + 5000);
    assertEquals(5.0, date.getTimeIntervalSinceReferenceDate());
    assertEquals(new NSDate(5.0), date);
    assertEquals(new NSDate(5.0).hashCode(), date.hashCode());
    assertEquals(5.0, binaryRoundTrip(date).getTimeIntervalSinceReferenceDate());
  }

  @Test
  public void testTextRepresentationIsParsed() throws Exception {
    String[] texts = {
      "2024-02-29T23:59:59Z",
      "2000-02-29T00:00:00Z",
      "1583-01-01T00:00:00Z",
      "1969-12-31T23:59:59Z",
      "9999-12-31T23:59:59Z",
    };

    for (String text : texts) {
      assertEquals(Instant.parse(text).toEpochMilli(), new NSDate(text).getDate().getTime(), text);
    }
  }

  /** Fields beyond their range roll over, and the fields do not need their full width. */
  @Test
  public void testLenientTextRepresentationIsParsed() throws Exception {
    assertEquals(new NSDate("2023-03-01T00:00:00Z"), new NSDate("2023-02-29T00:00:00Z"));
    assertEquals(new NSDate("1900-03-01T00:00:00Z"), new NSDate("1900-02-29T00:00:00Z"));
    assertEquals(new NSDate("2024-01-06T00:00:00Z"), new NSDate("2024-01-05T23:59:60Z"));
    assertEquals(new NSDate("2024-01-06T00:00:00Z"), new NSDate("2024-01-05T24:00:00Z"));
    assertEquals(new NSDate("2025-01-05T00:00:00Z"), new NSDate("2024-13-05T00:00:00Z"));
    assertEquals(new NSDate("2024-01-05T01:02:03Z"), new NSDate("2024-1-5T1:2:3Z"));
    assertEquals(new NSDate("2024-01-05T10:20:30Z"), new NSDate("2024-01-05 11:20:30 +0100"));
  }

  @Test
  public void testTextThatIsNotADateIsRejected() {
    for (String text :
        new String[] {"", "2024-01-05", "abcd-ef-ghTij:kl:mnZ", "2024-01-05Txx:20:30Z"}) {
      assertThrows(ParseException.class, () -> new NSDate(text), text);
    }
  }

  /** Includes dates of the Julian calendar, in which 1500 is a leap year, and a five-digit year. */
  @Test
  public void testTextRepresentationIsWritten() throws Exception {
    String[] texts = {
      "0001-01-01T00:00:00Z",
      "1500-02-29T12:00:00Z",
      "1582-10-04T23:59:59Z",
      "1582-10-15T00:00:00Z",
      "1582-12-31T23:59:59Z",
      "1583-01-01T00:00:00Z",
      "1969-12-31T23:59:59Z",
      "2024-02-29T23:59:59Z",
      "9999-12-31T23:59:59Z",
      "10000-01-01T00:00:00Z",
    };

    for (String text : texts) {
      NSArray array = new NSArray(new NSDate(text));
      assertTrue(array.toXMLPropertyList().contains("<date>" + text + "</date>"), text);
      assertTrue(array.toASCIIPropertyList().contains("\"" + text + "\""), text);
      String gnuStep = "<*D" + text.replace('T', ' ').replace("Z", " +0000") + ">";
      assertTrue(array.toGnuStepASCIIPropertyList().contains(gnuStep), text);
    }
  }

  /** The Thai locale has the Buddhist calendar and Thai digits. Both must not be used. */
  @Test
  public void testTextRepresentationIgnoresDefaultLocale() throws Exception {
    Locale defaultLocale = Locale.getDefault();
    Locale.setDefault(new Locale("th", "TH", "TH"));
    try {
      for (String text : new String[] {"1500-02-29T12:00:00Z", "2024-01-05T10:20:30Z"}) {
        String xml = new NSArray(new NSDate(text)).toXMLPropertyList();
        assertTrue(xml.contains("<date>" + text + "</date>"), text);
      }

      assertEquals(
          Instant.parse("2024-01-05T10:20:30Z").toEpochMilli(),
          new NSDate("2024-01-05 10:20:30 +0000").getDate().getTime());
    } finally {
      Locale.setDefault(defaultLocale);
    }
  }

  /** The text has no fraction of a second: it is cut off, also before 1970. */
  @Test
  public void testTextRepresentationOmitsMilliseconds() {
    assertTrue(new NSDate(new Date(999)).toXMLPropertyList().contains("1970-01-01T00:00:00Z"));
    assertTrue(new NSDate(new Date(-1)).toXMLPropertyList().contains("1969-12-31T23:59:59Z"));
    assertTrue(new NSDate(new Date(-1000)).toXMLPropertyList().contains("1969-12-31T23:59:59Z"));
    assertTrue(new NSDate(new Date(-1001)).toXMLPropertyList().contains("1969-12-31T23:59:58Z"));
  }

  @Test
  public void testCloneKeepsTimeInterval() {
    NSDate date = new NSDate(0.0006);
    NSDate clone = date.clone();
    assertEquals(date, clone);
    assertNotSame(date.getDate(), clone.getDate());
    assertEquals(0.0006, clone.getTimeIntervalSinceReferenceDate());
  }
}
