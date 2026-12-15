package dev.cloudeko.kms.internal;

import io.vertx.core.Future;

/**
 * The keys that encrypt the data keys of the callers of the service. {@link #encrypt} uses the primary key. A
 * ciphertext starts with the ID of the key that made it, and {@link #decrypt} uses that key. The service has one key,
 * which is the primary key.
 *
 * <p>
 * A ciphertext has 33 bytes more than its plaintext: a version byte, the 4-byte ID of the key, a 12-byte nonce that
 * is new for each call, the encrypted bytes and a 16-byte tag. The same plaintext gives a different ciphertext at each
 * call.
 *
 * <h2><a id="threads">Threads</a></h2>
 *
 * <p>
 * Every method may be called from any thread or Vert.x context. The returned futures complete on a Vert.x context, not
 * always the caller's. Encrypting and decrypting run on worker threads, never on an event loop.
 *
 * @see dev.cloudeko.kms.KeyManagementService
 */
public interface Keyset {

  /**
   * Encrypts bytes with the primary key. It does not check their length: the caller does.
   *
   * @param plaintext the bytes
   * @return the ciphertext, or a {@link java.security.GeneralSecurityException} when the key cannot encrypt
   */
  Future<byte[]> encrypt(byte[] plaintext);

  /**
   * Decrypts what {@link #encrypt} returned. It checks the tag before it returns a byte, so a ciphertext that does not
   * decrypt gives nothing of its plaintext.
   *
   * @param ciphertext the ciphertext
   * @return the bytes, or a {@link java.security.GeneralSecurityException} when the ciphertext was changed, cut short
   * or made longer, or when a key that is not in the keyset made it
   */
  Future<byte[]> decrypt(byte[] ciphertext);
}
