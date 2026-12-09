package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.*;

import com.dd.plist.*;
import java.io.*;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.ParseException;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.xml.sax.SAXParseException;

/** Regression tests for various issues and bugs that have been encountered */
public class IssueTest {
  @Test
  public void testGzipInputStream() throws Exception {
    File plistFile = new File("test-files/test-gzipinputstream-issue.plist");

    // Get the file input stream
    InputStream fileInputStream = Files.newInputStream(plistFile.toPath());

    // GZIP that file
    ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
    OutputStream gzipOutputStream = new GZIPOutputStream(byteArrayOutputStream);

    byte[] buffer = new byte[1024];
    for (int length; (length = fileInputStream.read(buffer)) != -1; ) {
      gzipOutputStream.write(buffer, 0, length);
    }

    fileInputStream.close();
    gzipOutputStream.close();

    // Create an GZIP input stream from the zipped byte array
    InputStream byteArrayInputStream =
        new ByteArrayInputStream(byteArrayOutputStream.toByteArray());
    InputStream gzipInputStream = new GZIPInputStream(byteArrayInputStream);

    // Parse the property list from that stream
    NSObject zippedObject = PropertyListParser.parse(gzipInputStream);
    NSObject normalObject = PropertyListParser.parse(plistFile);
    assertEquals(zippedObject, normalObject);
  }

  @Test
  public void testIssue31_FalsePositiveForGZipInsideDataElement() throws Exception {
    File plistFile = new File("test-files/github-issue31.plist");

    NSDictionary dict = (NSDictionary) PropertyListParser.parse(plistFile);
    NSDictionary files = (NSDictionary) dict.get("files2");
    NSData hash =
        (NSData)
            ((NSDictionary) files.get("Base.lproj/Main.storyboardc/MainController.nib"))
                .get("hash");
    assertEquals("1f8b2ef69414fa70ff578a697cfc0919235c8eff", HexConverter.toHex(hash.bytes()));
  }

  @Test
  public void testIssue42_OutOfMemoryErrorWhenBinaryPropertyListTrailerIsCorrupt() {
    File plistFile = new File("test-files/github-issue42.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue49_NSNumberToFloat() {
    NSNumber number = new NSNumber(1);
    assertEquals(1.0, number.toJavaObject(Float.class), 0.0);
  }

  @Test
  public void testIssue51_BillionLaughsAttack() {
    String plist =
        "<?xml version=\"1.0\"?>\n"
            + "<!DOCTYPE lolz [\n"
            + " <!ENTITY lol \"lol\">\n"
            + " <!ELEMENT lolz (#PCDATA)>\n"
            + " <!ENTITY lol1 \"&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;&lol;\">\n"
            + " <!ENTITY lol2 \"&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;&lol1;\">\n"
            + " <!ENTITY lol3 \"&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;&lol2;\">\n"
            + " <!ENTITY lol4 \"&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;&lol3;\">\n"
            + " <!ENTITY lol5 \"&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;&lol4;\">\n"
            + " <!ENTITY lol6 \"&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;&lol5;\">\n"
            + " <!ENTITY lol7 \"&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;&lol6;\">\n"
            + " <!ENTITY lol8 \"&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;&lol7;\">\n"
            + " <!ENTITY lol9 \"&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;&lol8;\">\n"
            + "]>\n"
            + "<lolz>&lol9;</lolz>";
    InputStream is = new ByteArrayInputStream(plist.getBytes());

    try {
      XMLPropertyListParser.parse(is);
    } catch (SAXParseException ex) {
      // Expected exception for older runtimes
    } catch (UnsupportedOperationException ex) {
      // Expected exception for newer runtimes, then the parser will complain about the invalid
      // DOCTYPE
    } catch (PropertyListFormatException ex) {
      // Expected exception for OpenJDK 17
    } catch (Exception ex) {
      fail(
          "Unexpected exception of type "
              + ex.getClass().getName()
              + " was thrown, with the message: "
              + ex.getMessage());
    }
  }

  @Test
  public void testIssue67_EmptyAsciiPlist() {
    String plist = "/* Localized versions of Info.plist keys */";
    InputStream is = new ByteArrayInputStream(plist.getBytes());

    assertThrows(ParseException.class, () -> ASCIIPropertyListParser.parse(is));
  }

  @Test
  public void testIssue72_OutOfMemory_BinaryPlist() {
    // The file declares an invalid offset table (offset size 0 and an out-of-range offset table
    // offset). Instead of exhausting memory it must be rejected with a PropertyListFormatException.
    File plistFile = new File("test-files/github-issue72.plist");
    assertThrows(
        PropertyListFormatException.class, () -> BinaryPropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_AsciiPropertyListWithNonHexadecimalData() {
    File plistFile = new File("test-files/github-issue73-1.plist");
    assertThrows(ParseException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_BinaryPropertyListHeaderWithTwoByteUnicodeChar() {
    File plistFile = new File("test-files/github-issue73-2.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_BinaryPropertyListDataTooShort() {
    File plistFile = new File("test-files/github-issue73-3.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_FileTooShort() {
    File plistFile = new File("test-files/github-issue73-4.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_AsciiPropertyListWithNullBytesInComment() {
    File plistFile = new File("test-files/github-issue73-5.plist");
    assertThrows(ParseException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue73_InvalidBinaryPropertyListHeader() {
    File plistFile = new File("test-files/github-issue73-6.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @ParameterizedTest
  @MethodSource("provideIssue74ErrorFiles")
  public void testIssue74_UnsupportedOperationException(File file) {
    assertThrows(PropertyListFormatException.class, (() -> PropertyListParser.parse(file)));
  }

  @ParameterizedTest
  @MethodSource("provideIssue75ErrorFiles")
  public void testIssue75_CyclicReferencesInBinaryPropertyLists(File file) {
    assertThrows(PropertyListFormatException.class, (() -> PropertyListParser.parse(file)));
  }

  @Test
  public void testIssue76_UnexpectedIllegalArgumentExceptionForInvalidNumberInAsciiPropertyList() {
    File plistFile = new File("test-files/github-issue76.plist");
    assertThrows(ParseException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue76_UnexpectedIllegalArgumentExceptionForInvalidNumberInXmlPropertyList() {
    File plistFile = new File("test-files/github-issue76-xml.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue78_NullReferenceExceptionForInvalidNSDictionaryKey() {
    File plistFile = new File("test-files/github-issue78.plist");
    assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
  }

  @Test
  public void testIssue80_ClassCastExceptionForUidAddedToSet() {
    NSSet set = new NSSet(true);
    assertDoesNotThrow(() -> set.addObject(new UID(null, BigInteger.valueOf(42))));
  }

  @Test
  public void testIssue88_providesCorrectErrorIndex() throws Exception {
    File plistFile = new File("test-files/github-issue88.plist");
    ParseException parseException =
        assertThrows(ParseException.class, () -> PropertyListParser.parse(plistFile));

    InputStream fileInputStream = Files.newInputStream(plistFile.toPath());
    String fileContents = readInputStream(fileInputStream, StandardCharsets.UTF_8);
    fileInputStream.close();

    int errorOffset = parseException.getErrorOffset();
    String unparseableString = fileContents.substring(errorOffset, errorOffset + 2);
    assertTrue(unparseableString.startsWith("\\"));
    assertTrue(parseException.getMessage().contains(unparseableString));
  }

  @ParameterizedTest
  @MethodSource("provideIssue82ErrorFiles")
  public void testIssue82_IndexOutOfBoundsExceptions(File file) {
    assertThrows(PropertyListFormatException.class, (() -> PropertyListParser.parse(file)));
  }

  @Test
  public void testIssue106_BinaryDateLosesMillisecond() throws Exception {
    // Written by Python's plistlib
    NSDictionary dict =
        (NSDictionary) PropertyListParser.parse(new File("test-files/github-issue106.plist"));
    NSDate plus = (NSDate) dict.get("plus");
    NSDate minus = (NSDate) dict.get("minus");
    NSDate subMillisecond = (NSDate) dict.get("subMillisecond");
    NSDate negativeSubMillisecond = (NSDate) dict.get("negativeSubMillisecond");

    assertEquals(978307201001L, plus.getDate().getTime());
    assertEquals(978307198999L, minus.getDate().getTime());
    assertEquals(0.0006, subMillisecond.getTimeIntervalSinceReferenceDate());
    assertEquals(978307200001L, subMillisecond.getDate().getTime());
    assertEquals(-0.0006, negativeSubMillisecond.getTimeIntervalSinceReferenceDate());
    assertEquals(978307199999L, negativeSubMillisecond.getDate().getTime());

    NSDictionary reparsed =
        (NSDictionary) BinaryPropertyListParser.parse(BinaryPropertyListWriter.writeToArray(dict));
    assertEquals(dict, reparsed);
    assertEquals(
        0.0006, ((NSDate) reparsed.get("subMillisecond")).getTimeIntervalSinceReferenceDate());

    for (long millis : new long[] {978307201001L, 978307198999L}) {
      NSDate original = new NSDate(new java.util.Date(millis));
      NSDate decoded =
          (NSDate) BinaryPropertyListParser.parse(BinaryPropertyListWriter.writeToArray(original));
      assertEquals(millis, decoded.getDate().getTime());
    }
  }

  private static Stream<Arguments> provideIssue75ErrorFiles() {
    return Stream.of(Objects.requireNonNull(new File("test-files/github-issue75/").listFiles()))
        .filter(Objects::nonNull)
        .map(Arguments::of);
  }

  private static Stream<Arguments> provideIssue74ErrorFiles() {
    return Stream.of(Objects.requireNonNull(new File("test-files/github-issue74/").listFiles()))
        .filter(Objects::nonNull)
        .map(Arguments::of);
  }

  private static Stream<Arguments> provideIssue82ErrorFiles() {
    return Stream.of(Objects.requireNonNull(new File("test-files/github-issue82/").listFiles()))
        .filter(Objects::nonNull)
        .map(Arguments::of);
  }

  @Test
  public void testGhsa2w5w_ExponentialHashingOfSharedReferencesInBinarySet() throws Exception {
    // An array chain in which each array references the previous one twice, inside a set
    File plistFile = new File("test-files/ghsa-2w5w-r4rc-9c47.plist");
    PropertyListFormatException inSet =
        assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
    assertTrue(inSet.getMessage().contains("referenced more than once"));

    // The same chain outside a set expands to too many objects as well
    File noSetFile = new File("test-files/ghsa-2w5w-r4rc-9c47-no-set.plist");
    PropertyListFormatException noSet =
        assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(noSetFile));
    assertTrue(noSet.getMessage().contains("more than 1000000 objects"));
  }

  @Test
  public void testGhsa2w5w_ExponentialComparisonOfEqualSharedReferenceChainsInBinarySet() {
    // Two separate but equal array chains in one set, which the set would compare in full
    File plistFile = new File("test-files/ghsa-2w5w-r4rc-9c47-two-chains.plist");
    PropertyListFormatException ex =
        assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
    assertTrue(ex.getMessage().contains("referenced more than once"));
  }

  @Test
  public void testGhsa2w5w_RepeatedContainerReferencesAreLimited() throws Exception {
    // Two references per level add 524,267 objects at 18 levels and 1,048,554 at 19 levels
    assertInstanceOf(
        NSArray.class, BinaryPropertyListParser.parse(sharedReferenceChain(18, 2, false)));
    assertThrows(
        PropertyListFormatException.class,
        () -> BinaryPropertyListParser.parse(sharedReferenceChain(19, 2, false)));

    // Many references on few levels stay below the limit: 14 on each of 5 levels add 579,176
    assertInstanceOf(
        NSArray.class, BinaryPropertyListParser.parse(sharedReferenceChain(5, 14, false)));
  }

  @Test
  public void testGhsa2w5w_RepeatedContainerReferencesAreRejectedInsideSets() throws Exception {
    // A set can hold an array that references a number twice, but not an array that does the same
    // with another array
    assertInstanceOf(NSSet.class, BinaryPropertyListParser.parse(sharedReferenceChain(1, 2, true)));
    assertThrows(
        PropertyListFormatException.class,
        () -> BinaryPropertyListParser.parse(sharedReferenceChain(2, 2, true)));
  }

  @Test
  public void testGhsa2w5w_RepeatedContainerReferenceIsAcceptedAfterSet() throws Exception {
    int[] zero = {0x10, 0};
    int[] pair = {0xA2, 0, 0}; // [zero, zero]
    int[] set = {0xC1, 1}; // {pair}
    int[] root = {0xA2, 2, 1}; // [set, pair]

    NSArray array =
        (NSArray) BinaryPropertyListParser.parse(binaryPropertyList(zero, pair, set, root));
    assertSame(((NSSet) array.objectAtIndex(0)).anyObject(), array.objectAtIndex(1));
  }

  @Test
  public void testGhsa2w5w_RepeatedContainerReferenceIsRejectedInOuterSetAfterNestedSet() {
    int[] zero = {0x10, 0};
    int[] pair = {0xA2, 0, 0}; // [zero, zero]
    int[] innerSet = {0xC1, 0}; // {zero}
    int[] pairs = {0xA2, 1, 1}; // [pair, pair]
    int[] outerSet = {0xC2, 2, 3}; // {innerSet, pairs}

    PropertyListFormatException ex =
        assertThrows(
            PropertyListFormatException.class,
            () ->
                BinaryPropertyListParser.parse(
                    binaryPropertyList(zero, pair, innerSet, pairs, outerSet)));
    assertTrue(ex.getMessage().contains("referenced more than once"));
  }

  @Test
  public void testGhsa2w5w_ContainerParsedOutsideSetIsRejectedInsideSet() {
    int[] zero = {0x10, 0};
    int[] pair = {0xA2, 0, 0}; // [zero, zero]
    int[] set = {0xC1, 1}; // {pair}
    int[] root = {0xA2, 1, 2}; // [pair, set]

    PropertyListFormatException ex =
        assertThrows(
            PropertyListFormatException.class,
            () -> BinaryPropertyListParser.parse(binaryPropertyList(zero, pair, set, root)));
    assertTrue(ex.getMessage().contains("referenced more than once"));
  }

  /**
   * Array i of the chain stands for 2^(i+1) - 1 objects, so parsing array 18 adds 524,267 objects.
   * The root array references nine arrays of the chain once more, which adds another 475,728. A
   * dictionary that stands for 3 objects and a set that stands for 2 fill up the remaining 5.
   */
  @Test
  public void testGhsa2w5w_RepeatedContainerReferencesMayAddExactlyOneMillionObjects()
      throws Exception {
    int[] key = {0x51, 'k'}; // object 19
    int[] dictionary = {0xD1, 19, 0}; // object 20: {k = 0}
    int[] set = {0xC1, 0}; // object 21: {0}

    // Second dictionary reference: + 3, second set reference: + 2, 1,000,000 in total
    int[] atLimit = {0xAD, 18, 17, 16, 15, 13, 8, 5, 3, 2, 20, 20, 21, 21};
    assertInstanceOf(
        NSArray.class,
        BinaryPropertyListParser.parse(sharedReferenceChain(18, 2, key, dictionary, set, atLimit)));

    // Second to fourth set reference: + 6, 1,000,001 in total
    int[] overLimit = {0xAD, 18, 17, 16, 15, 13, 8, 5, 3, 2, 21, 21, 21, 21};
    PropertyListFormatException ex =
        assertThrows(
            PropertyListFormatException.class,
            () ->
                BinaryPropertyListParser.parse(
                    sharedReferenceChain(18, 2, key, dictionary, set, overLimit)));
    assertTrue(ex.getMessage().contains("more than 1000000 objects"));
  }

  @Test
  public void testGhsa2w5w_RepeatedDictionaryAndSetReferencesAreRejectedInsideSets()
      throws Exception {
    int[] zero = {0x10, 0};
    int[] key = {0x51, 'k'};
    int[] dictionary = {0xD1, 1, 0}; // object 2: {k = 0}
    int[] set = {0xC1, 0}; // object 3: {0}

    // Outside a set, both can be referenced more than once
    int[] array = {0xA4, 2, 2, 3, 3};
    NSArray parsed =
        (NSArray)
            BinaryPropertyListParser.parse(binaryPropertyList(zero, key, dictionary, set, array));
    assertSame(parsed.objectAtIndex(0), parsed.objectAtIndex(1));
    assertSame(parsed.objectAtIndex(2), parsed.objectAtIndex(3));

    // Inside a set, neither can
    int[] outerSet = {0xC1, 4}; // object 5: {object 4}
    for (int[] inner : new int[][] {{0xA2, 2, 2}, {0xA2, 3, 3}}) {
      PropertyListFormatException ex =
          assertThrows(
              PropertyListFormatException.class,
              () ->
                  BinaryPropertyListParser.parse(
                      binaryPropertyList(zero, key, dictionary, set, inner, outerSet)));
      assertTrue(ex.getMessage().contains("referenced more than once"));
    }
  }

  /** A set parses each of its object references only once, so this is no repeated reference. */
  @Test
  public void testGhsa2w5w_SetThatListsTheSameContainerTwiceIsAccepted() throws Exception {
    int[] zero = {0x10, 0};
    int[] pair = {0xA2, 0, 0}; // [zero, zero]
    int[] set = {0xC2, 1, 1}; // {pair, pair}

    NSSet parsed = (NSSet) BinaryPropertyListParser.parse(binaryPropertyList(zero, pair, set));
    assertEquals(1, parsed.count());
  }

  @Test
  public void testGhsa39xg_ObjectIdsWithTheSameOffsetShareOneObject() throws Exception {
    // An array of 1,000 object IDs that all have the offset of the same 1,000 byte string
    File plistFile = new File("test-files/ghsa-39xg-4gf5-2xjc.plist");
    NSArray array = (NSArray) PropertyListParser.parse(plistFile);
    assertEquals(1000, array.count());
    assertEquals(1000, array.objectAtIndex(0).toString().length());
    assertSame(array.objectAtIndex(0), array.objectAtIndex(999));
  }

  /** Objects need not be stored in the order of their IDs, nor next to the IDs they share. */
  @Test
  public void testGhsa39xg_ObjectIdsWithTheSameOffsetShareOneObjectInAnyOrder() throws Exception {
    int[] objectTable = {0x51, 'a', 0x51, 'b', 0xA4, 0, 1, 2, 3}; // "a", "b", array of IDs 0 to 3
    NSArray array =
        (NSArray)
            BinaryPropertyListParser.parse(
                binaryPropertyListWithOffsets(objectTable, 10, 8, 10, 8, 12));
    NSString a = new NSString("a");
    NSString b = new NSString("b");
    assertEquals(new NSArray(b, a, b, a), array);
    assertSame(array.objectAtIndex(0), array.objectAtIndex(2));
    assertSame(array.objectAtIndex(1), array.objectAtIndex(3));
  }

  /** Object IDs whose shared offset is invalid are rejected like a single one. */
  @Test
  public void testGhsa39xg_ObjectIdsWithTheSameInvalidOffsetAreRejected() {
    int[] objectTable = {0xA2, 0, 1}; // array of IDs 0 and 1, which both have the offset 0xFF
    PropertyListFormatException ex =
        assertThrows(
            PropertyListFormatException.class,
            () ->
                BinaryPropertyListParser.parse(
                    binaryPropertyListWithOffsets(objectTable, 0xFF, 0xFF, 8)));
    assertTrue(ex.getMessage().contains("invalid object offset (255) for object 0"));
  }

  @Test
  public void testGhsa39xg_OverlappingObjectsAreRejected() {
    // An array of 1,000 strings of 1,000 bytes, each of which starts 4 bytes after the previous one
    File plistFile = new File("test-files/ghsa-39xg-4gf5-2xjc-overlap.plist");
    PropertyListFormatException ex =
        assertThrows(PropertyListFormatException.class, () -> PropertyListParser.parse(plistFile));
    assertTrue(ex.getMessage().contains("overlap"));
  }

  /** A set parses each object only once, also when it lists it under different object IDs. */
  @Test
  public void testGhsa39xg_SetThatListsAliasesOfTheSameContainerIsAccepted() throws Exception {
    int[] objectTable = {0x10, 0, 0xA2, 0, 0, 0xC2, 1, 2}; // zero, pair [zero, zero], set {1, 2}
    NSSet parsed =
        (NSSet)
            BinaryPropertyListParser.parse(
                binaryPropertyListWithOffsets(objectTable, 8, 10, 10, 13));
    assertEquals(1, parsed.count());
  }

  /**
   * An array that references itself under another object ID is a cycle. Parsing it a second time
   * would claim its reference list twice, which exceeds the size of the object table.
   */
  @Test
  public void testGhsa39xg_ArrayThatReferencesAnAliasOfItselfIsCyclic() {
    int[] array = {0xAA, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}; // object 1: object 0 ten times
    PropertyListFormatException ex =
        assertThrows(
            PropertyListFormatException.class,
            () -> BinaryPropertyListParser.parse(binaryPropertyListWithOffsets(array, 8, 8)));
    assertTrue(ex.getMessage().contains("cyclic"));
  }

  /**
   * Builds a binary property list with an integer and a chain of arrays on top of it, each of which
   * references the previous object the given number of times (at most 14). Optionally, a set
   * holding the chain is the root object.
   */
  private static byte[] sharedReferenceChain(int depth, int references, boolean inSet) {
    return inSet
        ? sharedReferenceChain(depth, references, new int[] {0xC1, depth})
        : sharedReferenceChain(depth, references);
  }

  /**
   * Builds a binary property list with an integer as object 0 and a chain of arrays on top of it as
   * objects 1 to depth, each of which references the previous object the given number of times (at
   * most 14). The given objects follow the chain, and the last object is the root object.
   */
  private static byte[] sharedReferenceChain(int depth, int references, int[]... moreObjects) {
    int[][] objects = new int[depth + 1 + moreObjects.length][];
    objects[0] = new int[] {0x10, 0};
    for (int i = 1; i <= depth; i++) {
      objects[i] = new int[references + 1];
      objects[i][0] = 0xA0 + references;
      for (int reference = 1; reference <= references; reference++) {
        objects[i][reference] = i - 1;
      }
    }

    System.arraycopy(moreObjects, 0, objects, depth + 1, moreObjects.length);
    return binaryPropertyList(objects);
  }

  /**
   * Builds a binary property list from the bytes of its objects, the last of which is the root
   * object. Object references and offsets take one byte each.
   */
  private static byte[] binaryPropertyList(int[]... objects) {
    int[] offsets = new int[objects.length];
    offsets[0] = 8;
    for (int i = 1; i < objects.length; i++) {
      offsets[i] = offsets[i - 1] + objects[i - 1].length;
    }

    int[] objectTable = Arrays.stream(objects).flatMapToInt(Arrays::stream).toArray();
    return binaryPropertyListWithOffsets(objectTable, offsets);
  }

  /**
   * Builds a binary property list from the bytes of its object table and the offsets of its
   * objects, so that objects can share or overlap bytes. The object with the last offset is the
   * root object. Object references and offsets take one byte each.
   */
  private static byte[] binaryPropertyListWithOffsets(int[] objectTable, int... offsets) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(new byte[] {'b', 'p', 'l', 'i', 's', 't', '0', '0'}, 0, 8);
    for (int objectByte : objectTable) {
      out.write(objectByte);
    }

    int offsetTableOffset = out.size();
    for (int offset : offsets) {
      out.write(offset);
    }

    ByteBuffer trailer = ByteBuffer.allocate(32);
    trailer.position(6);
    trailer.put((byte) 1).put((byte) 1);
    trailer.putLong(offsets.length).putLong(offsets.length - 1).putLong(offsetTableOffset);
    out.write(trailer.array(), 0, 32);
    return out.toByteArray();
  }

  private static String readInputStream(InputStream s, Charset charset) throws IOException {
    char[] buffer = new char[1024];
    StringBuilder sb = new StringBuilder();
    InputStreamReader inputStreamReader = new InputStreamReader(s, charset);
    for (int length; (length = inputStreamReader.read(buffer, 0, buffer.length)) != -1; ) {
      sb.append(buffer, 0, length);
    }
    return sb.toString();
  }
}
