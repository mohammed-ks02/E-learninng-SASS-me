package com.school.core.util;

import java.security.SecureRandom;
import java.util.UUID;

public final class IdGenerator {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final char[] CROCKFORD =
      "0123456789ABCDEFGHJKMNPQRSTVWXYZ".toCharArray();

  private IdGenerator() {}

  public static String uuid() {
    return UUID.randomUUID().toString();
  }

  public static String ulid() {
    long time = System.currentTimeMillis();
    byte[] data = new byte[16];
    data[0] = (byte) (time >>> 40);
    data[1] = (byte) (time >>> 32);
    data[2] = (byte) (time >>> 24);
    data[3] = (byte) (time >>> 16);
    data[4] = (byte) (time >>> 8);
    data[5] = (byte) time;
    byte[] random = new byte[10];
    RANDOM.nextBytes(random);
    System.arraycopy(random, 0, data, 6, random.length);
    return encodeBase32(data);
  }

  private static String encodeBase32(byte[] data) {
    char[] out = new char[26];
    int buffer = 0;
    int bitsLeft = 0;
    int index = 0;
    for (byte b : data) {
      buffer = (buffer << 8) | (b & 0xFF);
      bitsLeft += 8;
      while (bitsLeft >= 5 && index < out.length) {
        int value = (buffer >> (bitsLeft - 5)) & 0x1F;
        bitsLeft -= 5;
        out[index++] = CROCKFORD[value];
      }
    }
    if (index < out.length) {
      int value = (buffer << (5 - bitsLeft)) & 0x1F;
      out[index++] = CROCKFORD[value];
    }
    while (index < out.length) {
      out[index++] = CROCKFORD[0];
    }
    return new String(out);
  }
}
