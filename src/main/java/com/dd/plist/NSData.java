/*
 * plist - An open source library to parse and generate property lists
 * Copyright (C) 2011 Daniel Dreibrodt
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

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * The NSData class is a wrapper for a byte buffer.
 *
 * @author Daniel Dreibrodt
 * @see <a href="https://developer.apple.com/reference/foundation/nsdata" target="_blank">Foundation
 *     NSData documentation</a>
 */
public class NSData extends NSObject {
  private static final char[] HEX_DIGITS = "0123456789abcdef".toCharArray();

  private final byte[] bytes;

  /**
   * Creates a new NSData instance with the specified content.
   *
   * @param bytes The data content.
   */
  public NSData(byte[] bytes) {
    this.bytes = bytes;
  }

  /**
   * Creates a new NSData instance with the specified Base64 encoded content.
   *
   * @param base64 The Base64 encoded data content.
   * @throws IOException When the given string is not a proper Base64 formatted string.
   */
  public NSData(String base64) throws IOException {
    // Remove all white spaces from the string so that it is parsed completely
    // and not just until the first white space occurs.
    // Characters outside ISO-8859-1 become '?', which the decoder rejects.
    byte[] data = base64.getBytes(StandardCharsets.ISO_8859_1);
    int length = 0;
    for (byte b : data) {
      // Space, tab, line feed, vertical tab, form feed and carriage return
      if (b != ' ' && (b < '\t' || b > '\r')) {
        data[length++] = b;
      }
    }

    try {
      this.bytes =
          java.util.Base64.getDecoder()
              .decode(length == data.length ? data : Arrays.copyOf(data, length));
    } catch (IllegalArgumentException ex) {
      throw new IOException("The given string is not properly Base64 encoded.", ex);
    }
  }

  /**
   * Creates a new NSData instance with the specified file as content.
   *
   * @param file The file containing the data.
   * @throws FileNotFoundException If the file could not be found.
   * @throws IOException If the file could not be read.
   */
  public NSData(File file) throws IOException {
    this.bytes = new byte[(int) file.length()];
    RandomAccessFile raf = new RandomAccessFile(file, "r");
    raf.read(this.bytes);
    raf.close();
  }

  /**
   * Returns the bytes contained in this instance.
   *
   * @return The data as bytes
   */
  public byte[] bytes() {
    return this.bytes;
  }

  /**
   * Returns the number of bytes stored in this instance.
   *
   * @return The number of bytes contained in this object.
   */
  public int length() {
    return this.bytes.length;
  }

  /**
   * Copies data from this instance into the specified buffer.
   *
   * @param buf The byte buffer which will contain the data.
   * @param length The number of bytes to copy.
   */
  public void getBytes(ByteBuffer buf, int length) {
    buf.put(this.bytes, 0, Math.min(this.bytes.length, length));
  }

  /**
   * Copies data from this instance into the specified buffer.
   *
   * @param buf The byte buffer which will contain the data.
   * @param rangeStart The index from which to start copying.
   * @param rangeStop The index at which to stop copying.
   */
  public void getBytes(ByteBuffer buf, int rangeStart, int rangeStop) {
    buf.put(this.bytes, rangeStart, Math.min(this.bytes.length, rangeStop));
  }

  /**
   * Gets the Base64 encoded data contained in this instance.
   *
   * @return The data as a Base64 encoded <code>String</code>.
   */
  public String getBase64EncodedData() {
    return java.util.Base64.getEncoder().encodeToString(this.bytes);
  }

  @Override
  public boolean equals(Object obj) {
    if (obj == null) return false;
    return obj.getClass().equals(this.getClass())
        && Arrays.equals(((NSData) obj).bytes, this.bytes);
  }

  @Override
  public int hashCode() {
    int hash = 5;
    hash = 67 * hash + Arrays.hashCode(this.bytes);
    return hash;
  }

  @Override
  public NSData clone() {
    return new NSData(this.bytes.clone());
  }

  @Override
  public Object toJavaObject() {
    return this.bytes.clone();
  }

  @Override
  public int compareTo(NSObject o) {
    Objects.requireNonNull(o);
    if (o == this) {
      return 0;
    } else if (o instanceof NSData) {
      NSData other = (NSData) o;
      if (other.length() != this.length()) {
        return Integer.compare(this.length(), other.length());
      }

      for (int i = 0; i < this.bytes.length; i++) {
        int itemDiff = Byte.compare(this.bytes[i], other.bytes[i]);
        if (itemDiff != 0) {
          return itemDiff;
        }
      }

      return 0;
    } else {
      return this.getClass().getName().compareTo(o.getClass().getName());
    }
  }

  @Override
  void toXML(StringBuilder xml, int level) {
    this.indent(xml, level);
    xml.append("<data>");
    xml.append(NSObject.NEWLINE);
    this.indent(xml, level + 1);
    xml.append(this.getBase64EncodedData());
    xml.append(NSObject.NEWLINE);
    this.indent(xml, level);
    xml.append("</data>");
  }

  @Override
  void toBinary(BinaryPropertyListWriter out) throws IOException {
    out.writeIntHeader(0x4, this.bytes.length);
    out.write(this.bytes);
  }

  @Override
  void toASCII(StringBuilder ascii, int level, boolean gnuStep) {
    this.indent(ascii, level);
    ascii.append(ASCIIPropertyListParser.DATA_BEGIN_TOKEN);
    int indexOfLastNewLine = ascii.lastIndexOf(NEWLINE);
    for (int i = 0; i < this.bytes.length; i++) {
      int b = this.bytes[i] & 0xFF;
      ascii.append(HEX_DIGITS[b >> 4]).append(HEX_DIGITS[b & 0xF]);
      if (ascii.length() - indexOfLastNewLine > ASCII_LINE_LENGTH) {
        ascii.append(NEWLINE);
        indexOfLastNewLine = ascii.length();
      } else if ((i + 1) % 2 == 0 && i != this.bytes.length - 1) {
        ascii.append(' ');
      }
    }
    ascii.append(ASCIIPropertyListParser.DATA_END_TOKEN);
  }
}
