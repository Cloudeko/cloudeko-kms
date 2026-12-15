package dev.cloudeko.kms.impl;

import com.google.crypto.tink.Aead;
import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.RegistryConfiguration;
import com.google.crypto.tink.TinkJsonProtoKeysetFormat;
import com.google.crypto.tink.aead.AeadConfig;
import com.google.crypto.tink.aead.PredefinedAeadParameters;
import dev.cloudeko.kms.internal.Keyset;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.file.FileSystemException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.GeneralSecurityException;

/**
 * The JSON file of a keyset of Tink, the cryptography library of the service. {@link #open} reads the file, or makes
 * a keyset of one AES-256-GCM key when the file is missing. It writes the file in one write that fails when the file
 * exists, and never replaces it. A write that a crash cuts off leaves a file that is not a keyset, and the next
 * {@link #open} fails and names the file.
 */
final class KeysetFile {

  private final Vertx vertx;
  private final Path file;

  KeysetFile(Vertx vertx, Path file) {
    this.vertx = vertx;
    this.file = file;
  }

  /**
   * Opens the keyset in the file, or makes it when the file is missing. It runs on a worker thread.
   *
   * @return the keyset, or a {@link FileSystemException} naming the file, with the reason after a colon, when the file
   * cannot be read or written, is not a keyset, or has keys that do not encrypt with AES-GCM
   */
  Future<Keyset> open() {
    return vertx.<Keyset> executeBlocking(() -> {
      // Tink makes and reads only the types of key that are registered.
      AeadConfig.register();
      KeysetHandle keyset = Files.exists(file)
          ? TinkJsonProtoKeysetFormat.parseKeyset(Files.readString(file), InsecureSecretKeyAccess.get())
          : create();
      return new TinkKeyset(vertx, keyset.getPrimitive(RegistryConfiguration.get(), Aead.class));
    }).recover(failure -> Future.failedFuture(new FileSystemException("Keyset file '" + file + "' cannot be opened: "
        + failure.getMessage(), failure)));
  }

  private KeysetHandle create() throws GeneralSecurityException, IOException {
    KeysetHandle keyset = KeysetHandle.generateNew(PredefinedAeadParameters.AES256_GCM);
    Files.writeString(file, TinkJsonProtoKeysetFormat.serializeKeyset(keyset, InsecureSecretKeyAccess.get()),
        StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    return keyset;
  }
}
