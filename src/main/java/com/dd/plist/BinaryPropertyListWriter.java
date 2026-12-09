/*
 * plist - An open source library to parse and generate property lists
 * Copyright (C) 2012 Keith Randall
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
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Writes property lists in the binary format.
 *
 * @author Keith Randall
 */
public final class BinaryPropertyListWriter {

  private static final int VERSION_00 = 0;
  private static final int VERSION_10 = 10;
  private static final int VERSION_15 = 15;
  private static final int VERSION_20 = 20;

  private int version = VERSION_00;

  // The buffer does not grow beyond this size when there is an output stream to write it to
  private static final int MAX_STREAM_BUFFER_SIZE = 65536;
  private static final int MAX_ARRAY_SIZE = Integer.MAX_VALUE - 8;

  // output stream to the result file, or null if the property list is only written to the buffer
  private final OutputStream out;

  // bytes that have not been written to the output stream yet
  private byte[] buffer = new byte[512];
  private int position;

  // # of bytes written to the output stream so far
  private long flushed;

  // map from object to its ID
  private final Map<NSObject, Integer> idMap = new LinkedHashMap<>();
  private int idSizeInBytes;

  /**
   * Creates a new binary property list writer
   *
   * @param outStr The output stream into which the binary property list will be written, or {@code
   *     null} to keep it in the writer's buffer.
   * @param version The binary property list format version.
   */
  BinaryPropertyListWriter(OutputStream outStr, int version) {
    this.version = version;
    this.out = outStr;
  }

  /**
   * Finds out the minimum binary property list format version that can be used to save the given
   * NSObject tree.
   *
   * @param root Object root
   * @return Version code
   */
  private static int getMinimumRequiredVersion(NSObject root) {
    int minVersion = VERSION_00;
    if (root == null) {
      minVersion = VERSION_10;
    }
    if (root instanceof NSDictionary) {
      NSDictionary dict = (NSDictionary) root;
      for (NSObject o : dict.getHashMap().values()) {
        int v = getMinimumRequiredVersion(o);
        if (v > minVersion) minVersion = v;
      }
    } else if (root instanceof NSArray) {
      NSArray array = (NSArray) root;
      for (NSObject o : array.getArray()) {
        int v = getMinimumRequiredVersion(o);
        if (v > minVersion) minVersion = v;
      }
    } else if (root instanceof NSSet) {
      // Sets are only allowed in property lists v1+
      minVersion = VERSION_10;
      NSSet set = (NSSet) root;
      for (NSObject o : set.allObjects()) {
        int v = getMinimumRequiredVersion(o);
        if (v > minVersion) minVersion = v;
      }
    }
    return minVersion;
  }

  /**
   * Writes a binary plist file with the given object as the root.
   *
   * @param file The file to write to.
   * @param root The source of the data to write to the file.
   * @throws IOException If an I/O error occurs while writing to the file or the object structure
   *     contains data that cannot be saved.
   * @deprecated Use the overload that takes the root as first argument and the file as second.
   */
  @Deprecated
  public static void write(File file, NSObject root) throws IOException {
    write(root, file.toPath());
  }

  /**
   * Writes a binary plist file with the given object as the root.
   *
   * @param root The source of the data to write to the file.
   * @param file The file to write to.
   * @throws IOException If an I/O error occurs while writing to the file or the object structure
   *     contains data that cannot be saved.
   */
  public static void write(NSObject root, File file) throws IOException {
    write(root, file.toPath());
  }

  /**
   * Writes a binary plist file with the given object as the root.
   *
   * @param root The source of the data to write to the file.
   * @param file The file to write to.
   * @param createParentDirectories If set to true, the file's parent directories will be created.
   * @throws IOException If an I/O error occurs while writing to the file or the object structure
   *     contains data that cannot be saved.
   */
  public static void write(NSObject root, File file, boolean createParentDirectories)
      throws IOException {
    write(
        root,
        createParentDirectories ? PropertyListParser.createParentDirectories(file) : file.toPath());
  }

  /**
   * Writes a binary plist file with the given object as the root.
   *
   * @param root The source of the data to write to the file.
   * @param path The path of the file to write to.
   * @throws IOException If an I/O error occurs while writing to the file or the object structure
   *     contains data that cannot be saved.
   */
  public static void write(NSObject root, Path path) throws IOException {
    Objects.requireNonNull(root, "The root object is null.");

    try (OutputStream fileOutputStream = Files.newOutputStream(path)) {
      write(fileOutputStream, root);
    }
  }

  /**
   * Writes a binary plist serialization of the given object as the root. This method does not close
   * the output stream.
   *
   * @param out The stream to write to.
   * @param root The source of the data to write to the stream.
   * @throws IOException If an I/O error occurs while writing to the stream or the object structure
   *     contains data that cannot be saved.
   * @deprecated Use the overload that takes the root as first argument and the stream as second.
   */
  @Deprecated
  public static void write(OutputStream out, NSObject root) throws IOException {
    write(root, out);
  }

  /**
   * Writes a binary plist serialization of the given object as the root. This method does not close
   * the output stream.
   *
   * @param root The source of the data to write to the stream.
   * @param out The stream to write to.
   * @throws IOException If an I/O error occurs while writing to the stream or the object structure
   *     contains data that cannot be saved.
   */
  public static void write(NSObject root, OutputStream out) throws IOException {
    Objects.requireNonNull(root, "The root object is null.");
    Objects.requireNonNull(out, "The output stream is null.");

    writeWithNewWriter(root, out);
  }

  /**
   * Writes a binary plist serialization of the given object as the root into a byte array.
   *
   * @param root The root object of the property list
   * @return The byte array containing the serialized property list
   * @throws IOException If an I/O error occurs while writing to the stream or the object structure
   *     contains data that cannot be saved.
   */
  public static byte[] writeToArray(NSObject root) throws IOException {
    Objects.requireNonNull(root, "The root object is null.");

    BinaryPropertyListWriter w = writeWithNewWriter(root, null);
    return Arrays.copyOf(w.buffer, w.position);
  }

  private static BinaryPropertyListWriter writeWithNewWriter(NSObject root, OutputStream out)
      throws IOException {
    int minVersion = getMinimumRequiredVersion(root);
    if (minVersion > VERSION_00) {
      String versionString =
          minVersion == VERSION_10
              ? "v1.0"
              : (minVersion == VERSION_15 ? "v1.5" : (minVersion == VERSION_20 ? "v2.0" : "v0.0"));
      throw new IOException(
          "The given property list structure cannot be saved. "
              + "The required version of the binary format ("
              + versionString
              + ") is not yet supported.");
    }

    BinaryPropertyListWriter w = new BinaryPropertyListWriter(out, minVersion);
    w.write(root);
    return w;
  }

  void write(NSObject root) throws IOException {
    // magic bytes
    this.write(new byte[] {'b', 'p', 'l', 'i', 's', 't'});

    // version
    switch (this.version) {
      case VERSION_00:
        {
          this.write(new byte[] {'0', '0'});
          break;
        }
      case VERSION_10:
        {
          this.write(new byte[] {'1', '0'});
          break;
        }
      case VERSION_15:
        {
          this.write(new byte[] {'1', '5'});
          break;
        }
      case VERSION_20:
        {
          this.write(new byte[] {'2', '0'});
          break;
        }
      default:
        break;
    }

    // assign IDs to all the objects.
    root.assignIDs(this);

    this.idSizeInBytes = computeIdSizeInBytes(this.idMap.size());

    // offsets of each object, indexed by ID
    long[] offsets = new long[this.idMap.size()];

    // write each object, save offset
    for (Map.Entry<NSObject, Integer> entry : this.idMap.entrySet()) {
      NSObject obj = entry.getKey();
      int id = entry.getValue();
      offsets[id] = this.flushed + this.position;
      if (obj == null) {
        this.write(0x00);
      } else {
        obj.toBinary(this);
      }
    }

    // write offset table
    long offsetTableOffset = this.flushed + this.position;
    int offsetSizeInBytes = this.computeOffsetSizeInBytes(offsetTableOffset);
    for (long offset : offsets) {
      this.writeBytes(offset, offsetSizeInBytes);
    }

    if (this.version != VERSION_15) {
      // write trailer
      // 6 null bytes
      this.write(new byte[6]);
      // size of an offset
      this.write(offsetSizeInBytes);
      // size of a ref
      this.write(this.idSizeInBytes);
      // number of objects
      this.writeLong(this.idMap.size());
      // top object
      this.writeLong(this.idMap.get(root));
      // offset table offset
      this.writeLong(offsetTableOffset);
    }

    if (this.out != null) {
      this.flushBuffer();
      this.out.flush();
    }
  }

  void assignID(NSObject obj) {
    if (!this.idMap.containsKey(obj)) {
      this.idMap.put(obj, this.idMap.size());
    }
  }

  int getID(NSObject obj) {
    return this.idMap.get(obj);
  }

  private static int computeIdSizeInBytes(int numberOfIds) {
    if (numberOfIds < 256) return 1;
    if (numberOfIds < 65536) return 2;
    return 4;
  }

  private int computeOffsetSizeInBytes(long maxOffset) {
    if (maxOffset < 256) return 1;
    if (maxOffset < 65536) return 2;
    if (maxOffset < 4294967296L) return 4;
    return 8;
  }

  void writeIntHeader(int kind, int value) throws IOException {
    assert value >= 0;
    if (value < 15) {
      this.write((kind << 4) + value);
    } else if (value < 256) {
      this.write((kind << 4) + 15);
      this.write(0x10);
      this.writeBytes(value, 1);
    } else if (value < 65536) {
      this.write((kind << 4) + 15);
      this.write(0x11);
      this.writeBytes(value, 2);
    } else {
      this.write((kind << 4) + 15);
      this.write(0x12);
      this.writeBytes(value, 4);
    }
  }

  void write(int b) throws IOException {
    if (this.position == this.buffer.length) {
      this.makeRoom(1);
    }

    this.buffer[this.position++] = (byte) b;
  }

  void write(byte[] bytes) throws IOException {
    if (bytes.length > this.buffer.length - this.position) {
      if (this.out != null && bytes.length >= MAX_STREAM_BUFFER_SIZE) {
        // Too large for the buffer, write it to the output stream without copying it
        this.flushBuffer();
        this.out.write(bytes);
        this.flushed += bytes.length;
        return;
      }

      this.makeRoom(bytes.length);
    }

    System.arraycopy(bytes, 0, this.buffer, this.position, bytes.length);
    this.position += bytes.length;
  }

  void writeBytes(long value, int bytes) throws IOException {
    if (bytes > this.buffer.length - this.position) {
      this.makeRoom(bytes);
    }

    // write low-order bytes big-endian style
    for (int i = bytes - 1; i >= 0; i--) {
      this.buffer[this.position++] = (byte) (value >> (8 * i));
    }
  }

  /**
   * Makes room in the buffer by growing it or, once it has its maximum size for an output stream,
   * by writing its content to the output stream.
   *
   * @param length The number of bytes that must fit into the buffer. If there is an output stream,
   *     at most {@link #MAX_STREAM_BUFFER_SIZE}.
   */
  private void makeRoom(int length) throws IOException {
    long required = (long) this.position + length;
    if (this.out != null && required > MAX_STREAM_BUFFER_SIZE) {
      this.flushBuffer();
      required = length;
    }

    if (required > this.buffer.length) {
      if (required > MAX_ARRAY_SIZE) {
        throw new OutOfMemoryError("The property list does not fit into a byte array.");
      }

      long maxSize = this.out != null ? MAX_STREAM_BUFFER_SIZE : MAX_ARRAY_SIZE;
      long newSize = Math.min(Math.max(required, 2L * this.buffer.length), maxSize);
      this.buffer = Arrays.copyOf(this.buffer, (int) newSize);
    }
  }

  private void flushBuffer() throws IOException {
    this.out.write(this.buffer, 0, this.position);
    this.flushed += this.position;
    this.position = 0;
  }

  void writeID(int id) throws IOException {
    this.writeBytes(id, this.idSizeInBytes);
  }

  void writeLong(long value) throws IOException {
    this.writeBytes(value, 8);
  }

  void writeDouble(double value) throws IOException {
    this.writeLong(Double.doubleToRawLongBits(value));
  }
}
