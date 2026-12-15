package dev.cloudeko.kms.impl;

import com.google.crypto.tink.Aead;
import dev.cloudeko.kms.internal.Keyset;
import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * A {@link Keyset} over the AEAD primitive of a keyset of Tink, which is safe to use from many threads at once. It
 * encrypts with no associated data, and runs each call on a worker thread without waiting for the calls before it.
 */
final class TinkKeyset implements Keyset {

  private static final byte[] ASSOCIATED_DATA = new byte[0];

  private final Vertx vertx;
  private final Aead aead;

  TinkKeyset(Vertx vertx, Aead aead) {
    this.vertx = vertx;
    this.aead = aead;
  }

  @Override
  public Future<byte[]> encrypt(byte[] plaintext) {
    return vertx.executeBlocking(() -> aead.encrypt(plaintext, ASSOCIATED_DATA), false);
  }

  @Override
  public Future<byte[]> decrypt(byte[] ciphertext) {
    return vertx.executeBlocking(() -> aead.decrypt(ciphertext, ASSOCIATED_DATA), false);
  }
}
