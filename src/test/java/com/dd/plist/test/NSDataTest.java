package com.dd.plist.test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dd.plist.NSArray;
import com.dd.plist.NSData;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

public class NSDataTest {

  @Test
  public void stringConstructor_decodesBase64() throws IOException {
    NSData data = new NSData("SGVsbG8sIHdvcmxkIQ==");

    assertArrayEquals("Hello, world!".getBytes(StandardCharsets.UTF_8), data.bytes());
  }

  @Test
  public void stringConstructor_ignoresWhitespace() throws IOException {
    NSData data = new NSData("\r\n\tSGVs\n bG8s\tIHdv\u000B\fcmxkIQ==\r\n");

    assertArrayEquals("Hello, world!".getBytes(StandardCharsets.UTF_8), data.bytes());
  }

  @Test
  public void stringConstructor_rejectsInvalidBase64WithIOException() {
    assertThrows(IOException.class, () -> new NSData("not base64!"));
  }

  @Test
  public void stringConstructor_rejectsCharactersThatAreNeitherBase64NorWhitespace() {
    String[] invalid = {
      // No-break space and line separator are not among the whitespace that is ignored
      "SGVs\u00A0bG8sIHdvcmxkIQ==",
      "SGVs\u2028bG8sIHdvcmxkIQ==",
      "SGVs\u001FbG8sIHdvcmxkIQ==",
      // U+0153 and U+0053 (S) have the same low byte
      "\u0153GVsbG8sIHdvcmxkIQ==",
    };

    for (String base64 : invalid) {
      assertThrows(IOException.class, () -> new NSData(base64), base64);
    }
  }

  @Test
  public void toASCIIPropertyList_writesTwoLowercaseHexDigitsPerByte() {
    NSData data = new NSData(new byte[] {0x00, 0x0F, 0x10, (byte) 0x9A, (byte) 0xFF});

    String ascii = new NSArray(data).toASCIIPropertyList();
    assertTrue(ascii.contains("<000f 109a ff>"), ascii);
  }

  @Test
  public void getBase64EncodedData_encodesBytes() {
    NSData data = new NSData("Hello, world!".getBytes(StandardCharsets.UTF_8));

    assertEquals("SGVsbG8sIHdvcmxkIQ==", data.getBase64EncodedData());
  }
}
