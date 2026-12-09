/*
 * plist - An open source library to parse and generate property lists
 * Copyright (C) 2022 Daniel Dreibrodt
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

/**
 * Keeps track of the stack of parsed objects in a binary property list.
 *
 * @author Daniel Dreibrodt
 */
class ParsedObjectStack {

  /**
   * The maximum number of nested objects that will be parsed. This protects against {@link
   * StackOverflowError}s caused by excessively (or maliciously) nested structures, while still
   * allowing very deeply nested legitimate property lists to be parsed.
   */
  static final int MAX_NESTING_DEPTH = 512;

  /** The error message used by all parsers when {@link #MAX_NESTING_DEPTH} is exceeded. */
  static final String NESTING_DEPTH_EXCEEDED_MESSAGE =
      "The nesting depth of the property list exceeds the maximum supported depth of "
          + MAX_NESTING_DEPTH
          + ".";

  private final ParsedObjectStack parent;
  private final int offset;
  private final int depth;

  private ParsedObjectStack(ParsedObjectStack parent, int offset) {
    this.parent = parent;
    this.offset = offset;
    this.depth = parent == null ? 0 : parent.depth + 1;
  }

  /**
   * Creates a new stack that contains no object offsets.
   *
   * @return The stack.
   */
  public static ParsedObjectStack empty() {
    return new ParsedObjectStack(null, -1);
  }

  /**
   * Tries to push the specified object offset onto the stack, checking that it is not already on
   * the stack and that the maximum nesting depth has not been exceeded.
   *
   * @param offset The object offset.
   * @return The new stack with the added object offset.
   * @throws PropertyListFormatException The stack already contained that object offset (indicating
   *     a cyclic reference), or the maximum nesting depth was exceeded.
   */
  public ParsedObjectStack push(int offset) throws PropertyListFormatException {
    if (this.depth >= MAX_NESTING_DEPTH) {
      throw new PropertyListFormatException(NESTING_DEPTH_EXCEEDED_MESSAGE);
    }

    this.throwIfOnStack(offset);
    return new ParsedObjectStack(this, offset);
  }

  private void throwIfOnStack(int offset) throws PropertyListFormatException {
    for (ParsedObjectStack current = this; current.parent != null; current = current.parent) {
      if (current.offset == offset) {
        throw new PropertyListFormatException(
            "The given binary property list contains a cyclic reference.");
      }
    }
  }
}
