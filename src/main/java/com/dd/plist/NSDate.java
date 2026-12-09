/*
 * plist - An open source library to parse and generate property lists
 * Copyright (C) 2011 Daniel Dreibrodt, Keith Randall
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package com.dd.plist;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;
import java.util.TimeZone;

/**
 * The NSDate class wraps a date.
 *
 * <p>Like Foundation's NSDate, an instance stores its value as a time interval in seconds since the
 * reference date (2001-01-01 00:00:00 UTC), held as a {@code double}. That value is what binary
 * property lists contain, so a date read from a binary property list is written back unchanged. The
 * {@link Date} returned by {@link #getDate()} is that interval rounded to the nearest millisecond.
 *
 * @author Daniel Dreibrodt
 * @see <a href="https://developer.apple.com/reference/foundation/nsdate" target="_blank">Foundation
 *     NSDate documentation</a>
 */
public class NSDate extends NSObject {

  private final Date date;
  private final double timeIntervalSinceReferenceDate;
  private final long dateMillis;

  // EPOCH = new SimpleDateFormat("yyyy MM dd zzz").parse("2001 01 01 GMT").getTime();
  // ...but that's annoying in a static initializer because it can throw exceptions, ick.
  // So we just hardcode the correct value.
  private static final long EPOCH = 978307200000L;

  // Only used for the text and the dates that parseDefaultFormat and appendDateString leave out.
  // With a fixed locale, as the default locale can have another calendar and other digits.
  private static final SimpleDateFormat sdfDefault =
      new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
  private static final SimpleDateFormat sdfGnuStep =
      new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US);

  static {
    sdfDefault.setTimeZone(TimeZone.getTimeZone("GMT"));
    sdfGnuStep.setTimeZone(TimeZone.getTimeZone("GMT"));
  }

  // SimpleDateFormat uses the Julian calendar for dates before 1582-10-15 and more than four
  // digits for years after 9999, so only the years in between are converted without it.
  private static final int MIN_DIRECT_YEAR = 1583;
  private static final int MAX_DIRECT_YEAR = 9999;

  private static final String DEFAULT_FORMAT_SHAPE = "dddd-dd-ddTdd:dd:ddZ";

  /**
   * Creates new NSDate instance from its binary representation.
   *
   * @param bytes The binary date representation.
   */
  public NSDate(byte[] bytes) {
    this(bytes, 0, bytes.length);
  }

  /**
   * Creates a new NSDate instance from its binary representation.
   *
   * @param bytes The byte array containing the date data.
   * @param startIndex The index within the array at which the date data begins.
   * @param endIndex The index within the array at which the data date ends.
   */
  public NSDate(byte[] bytes, final int startIndex, final int endIndex) {
    // dates are 8 byte big-endian double, seconds since the epoch
    this(BinaryPropertyListParser.parseDouble(bytes, startIndex, endIndex));
  }

  /**
   * Creates a new NSDate instance from a time interval relative to the reference date (2001-01-01
   * 00:00:00 UTC). The time interval is stored exactly. The {@link Date} returned by {@link
   * #getDate()} is the time interval rounded to the nearest millisecond, limited to the range of
   * {@link Date}. A time interval that is not a number is represented by the reference date.
   *
   * @param timeIntervalSinceReferenceDate The number of seconds since the reference date. Negative
   *     values denote dates before the reference date.
   * @see <a
   *     href="https://developer.apple.com/documentation/foundation/nsdate/init(timeintervalsincereferencedate:)"
   *     target="_blank">Foundation NSDate init(timeIntervalSinceReferenceDate:)</a>
   */
  public NSDate(double timeIntervalSinceReferenceDate) {
    this.timeIntervalSinceReferenceDate = timeIntervalSinceReferenceDate;
    this.dateMillis = toMillis(timeIntervalSinceReferenceDate);
    this.date = new Date(this.dateMillis);
  }

  /**
   * Creates a new NSDate instance from is textual representation. The textual representation must
   * adhere to one of the following patterns. For XML property lists: <code>yyyy-MM-dd'T'HH:mm:ss'Z'
   * </code> For ASCII property lists: <code>yyyy-MM-dd HH:mm:ss Z</code>
   *
   * @param textRepresentation The textual representation of the date.
   * @throws ParseException If the date could not be parsed, i.e. it does not match the expected
   *     pattern.
   */
  public NSDate(String textRepresentation) throws ParseException {
    this.date = parseDateString(textRepresentation);
    this.dateMillis = this.date.getTime();
    this.timeIntervalSinceReferenceDate = toTimeInterval(this.dateMillis);
  }

  /**
   * Creates a new NSDate instance.
   *
   * @param d The date.
   */
  public NSDate(Date d) {
    if (d == null) throw new IllegalArgumentException("Date cannot be null");
    this.date = d;
    this.dateMillis = d.getTime();
    this.timeIntervalSinceReferenceDate = toTimeInterval(this.dateMillis);
  }

  private NSDate(Date d, double timeIntervalSinceReferenceDate) {
    this.date = d;
    this.dateMillis = d.getTime();
    this.timeIntervalSinceReferenceDate = timeIntervalSinceReferenceDate;
  }

  /**
   * Converts a time interval since the reference date to milliseconds since the Unix epoch,
   * rounding to the nearest millisecond. Values beyond the range of a long are clamped and NaN is
   * mapped to the reference date.
   *
   * @param timeIntervalSinceReferenceDate The number of seconds since the reference date.
   * @return The number of milliseconds since the Unix epoch.
   */
  private static long toMillis(double timeIntervalSinceReferenceDate) {
    // Math.round saturates at Long.MIN_VALUE/Long.MAX_VALUE, only the addition can overflow
    long offset = Math.round(1000 * timeIntervalSinceReferenceDate);
    return offset > Long.MAX_VALUE - EPOCH ? Long.MAX_VALUE : EPOCH + offset;
  }

  private static double toTimeInterval(long millis) {
    return (millis - EPOCH) / 1000.0;
  }

  /**
   * Parses a date string and creates a Java Date object from it.
   *
   * @param textRepresentation The date string as found in an ASCII or XML property list
   * @return The parsed Date
   * @throws ParseException If the given string cannot be parsed.
   */
  private static Date parseDateString(String textRepresentation) throws ParseException {
    Date parsed = parseDefaultFormat(textRepresentation);
    return parsed != null ? parsed : parseWithDateFormats(textRepresentation);
  }

  /**
   * Parses a date string that has exactly the form <code>yyyy-MM-dd'T'HH:mm:ss'Z'</code>, a year
   * from {@link #MIN_DIRECT_YEAR} on and no field beyond its range. Everything else is left to the
   * lenient {@link SimpleDateFormat} instances.
   *
   * @param text The date string.
   * @return The parsed date, or null if the string has another form.
   */
  private static Date parseDefaultFormat(String text) {
    if (text.length() != DEFAULT_FORMAT_SHAPE.length()) {
      return null;
    }

    for (int i = 0; i < DEFAULT_FORMAT_SHAPE.length(); i++) {
      char c = text.charAt(i);
      char expected = DEFAULT_FORMAT_SHAPE.charAt(i);
      if (expected == 'd' ? c < '0' || c > '9' : c != expected) {
        return null;
      }
    }

    int year = parseDigits(text, 0, 4);
    int month = parseDigits(text, 5, 7);
    int day = parseDigits(text, 8, 10);
    int hour = parseDigits(text, 11, 13);
    int minute = parseDigits(text, 14, 16);
    int second = parseDigits(text, 17, 19);
    if (year < MIN_DIRECT_YEAR
        || month < 1
        || month > 12
        || day < 1
        || day > Month.of(month).length(Year.isLeap(year))
        || hour > 23
        || minute > 59
        || second > 59) {
      return null;
    }

    long seconds =
        LocalDate.of(year, month, day).toEpochDay() * 86400 + hour * 3600 + minute * 60 + second;
    return new Date(seconds * 1000);
  }

  private static int parseDigits(String text, int start, int end) {
    int value = 0;
    for (int i = start; i < end; i++) {
      value = 10 * value + (text.charAt(i) - '0');
    }

    return value;
  }

  /** Synchronized because the underlying SimpleDateFormat instances are not thread-safe. */
  private static synchronized Date parseWithDateFormats(String textRepresentation)
      throws ParseException {
    try {
      return sdfDefault.parse(textRepresentation);
    } catch (ParseException ex) {
      return sdfGnuStep.parse(textRepresentation);
    }
  }

  /**
   * Appends the string representation of a Java Date object, formatted according to the
   * specification for XML property list dates or for GnuStep ASCII property list dates.
   *
   * @param text The text to append to.
   * @param date The date which should be represented.
   * @param gnuStep Whether to use the GnuStep format.
   */
  private static void appendDateString(StringBuilder text, Date date, boolean gnuStep) {
    LocalDateTime time =
        LocalDateTime.ofEpochSecond(Math.floorDiv(date.getTime(), 1000L), 0, ZoneOffset.UTC);
    if (time.getYear() < MIN_DIRECT_YEAR || time.getYear() > MAX_DIRECT_YEAR) {
      text.append(formatWithDateFormat(date, gnuStep));
      return;
    }

    appendTwoDigits(text, time.getYear() / 100);
    appendTwoDigits(text, time.getYear() % 100);
    text.append('-');
    appendTwoDigits(text, time.getMonthValue());
    text.append('-');
    appendTwoDigits(text, time.getDayOfMonth());
    text.append(gnuStep ? ' ' : 'T');
    appendTwoDigits(text, time.getHour());
    text.append(':');
    appendTwoDigits(text, time.getMinute());
    text.append(':');
    appendTwoDigits(text, time.getSecond());
    text.append(gnuStep ? " +0000" : "Z");
  }

  private static void appendTwoDigits(StringBuilder text, int value) {
    text.append((char) ('0' + value / 10)).append((char) ('0' + value % 10));
  }

  /** Synchronized because the underlying SimpleDateFormat instances are not thread-safe. */
  private static synchronized String formatWithDateFormat(Date date, boolean gnuStep) {
    return (gnuStep ? sdfGnuStep : sdfDefault).format(date);
  }

  /**
   * Gets the date. Its precision is limited to milliseconds, see {@link
   * #getTimeIntervalSinceReferenceDate()} for the exact value. Changes to the returned date are
   * reflected by this NSDate.
   *
   * @return The date.
   */
  public Date getDate() {
    return this.date;
  }

  /**
   * Gets the exact time interval between this date and the reference date (2001-01-01 00:00:00
   * UTC). If the {@link Date} returned by {@link #getDate()} has been modified, the time interval
   * is derived from its new value.
   *
   * @return The number of seconds since the reference date. Negative values denote dates before the
   *     reference date.
   * @see <a
   *     href="https://developer.apple.com/documentation/foundation/nsdate/timeintervalsincereferencedate"
   *     target="_blank">Foundation NSDate timeIntervalSinceReferenceDate</a>
   */
  public double getTimeIntervalSinceReferenceDate() {
    long millis = this.date.getTime();
    return millis == this.dateMillis ? this.timeIntervalSinceReferenceDate : toTimeInterval(millis);
  }

  /**
   * Checks whether this NSDate is equal to another object. Two NSDate instances are equal when
   * their time intervals since the reference date are identical, so dates that only differ below
   * one millisecond are not equal even though their {@link #getDate()} values are.
   *
   * @param obj The object to compare to.
   * @return Whether the object is an NSDate with the same time interval.
   */
  @Override
  public boolean equals(Object obj) {
    if (obj == null) return false;
    return obj.getClass().equals(this.getClass())
        && Double.doubleToRawLongBits(this.getTimeIntervalSinceReferenceDate())
            == Double.doubleToRawLongBits(((NSDate) obj).getTimeIntervalSinceReferenceDate());
  }

  @Override
  public int hashCode() {
    return Long.hashCode(Double.doubleToRawLongBits(this.getTimeIntervalSinceReferenceDate()));
  }

  @Override
  public NSDate clone() {
    return new NSDate((Date) this.getDate().clone(), this.getTimeIntervalSinceReferenceDate());
  }

  @Override
  void toXML(StringBuilder xml, int level) {
    this.indent(xml, level);
    xml.append("<date>");
    appendDateString(xml, this.date, false);
    xml.append("</date>");
  }

  @Override
  void toBinary(BinaryPropertyListWriter out) throws IOException {
    out.write(0x33);
    out.writeDouble(this.getTimeIntervalSinceReferenceDate());
  }

  /**
   * Generates a string representation of the date.
   *
   * @return A string representation of the date.
   * @see java.util.Date#toString()
   */
  @Override
  public String toString() {
    return this.date.toString();
  }

  @Override
  public Object toJavaObject() {
    return this.date;
  }

  @Override
  public int compareTo(NSObject o) {
    Objects.requireNonNull(o);
    if (o == this) {
      return 0;
    } else if (o instanceof NSDate) {
      double thisInterval = this.getTimeIntervalSinceReferenceDate();
      double otherInterval = ((NSDate) o).getTimeIntervalSinceReferenceDate();
      int result = Double.compare(thisInterval, otherInterval);
      // Double.compare treats all NaN values as equal, distinguish them as equals() does
      return result != 0
          ? result
          : Long.compare(
              Double.doubleToRawLongBits(thisInterval), Double.doubleToRawLongBits(otherInterval));
    } else {
      return this.getClass().getName().compareTo(o.getClass().getName());
    }
  }

  @Override
  void toASCII(StringBuilder ascii, int level, boolean gnuStep) {
    this.indent(ascii, level);
    if (gnuStep) {
      ascii.append("<*D");
      appendDateString(ascii, this.date, true);
      ascii.append('>');
    } else {
      ascii.append('"');
      appendDateString(ascii, this.date, false);
      ascii.append('"');
    }
  }
}
