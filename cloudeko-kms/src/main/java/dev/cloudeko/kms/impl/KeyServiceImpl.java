package dev.cloudeko.kms.impl;

import com.google.protobuf.ByteString;
import dev.cloudeko.kms.api.v1.DecryptRequest;
import dev.cloudeko.kms.api.v1.DecryptResponse;
import dev.cloudeko.kms.api.v1.EncryptRequest;
import dev.cloudeko.kms.api.v1.EncryptResponse;
import dev.cloudeko.kms.api.v1.GetStatusRequest;
import dev.cloudeko.kms.api.v1.GetStatusResponse;
import dev.cloudeko.kms.api.v1.KeyServiceService;
import dev.cloudeko.kms.internal.Keyset;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.security.GeneralSecurityException;

/**
 * The calls of {@code cloudeko.kms.v1.KeyService} over a {@link Keyset}. {@code Encrypt} accepts a plaintext of 1 to
 * 64 bytes, the length of a data key, so the service cannot be used to encrypt data. It fails any other length with
 * {@code INVALID_ARGUMENT}. {@code Decrypt} fails a ciphertext that does not decrypt with {@code INVALID_ARGUMENT}.
 * An error never contains a plaintext or a ciphertext.
 */
final class KeyServiceImpl extends KeyServiceService {

  private static final int MAX_PLAINTEXT_LENGTH = 64;

  private final Keyset keyset;

  KeyServiceImpl(Keyset keyset) {
    this.keyset = keyset;
  }

  @Override
  public Future<GetStatusResponse> getStatus(GetStatusRequest request) {
    return Future.succeededFuture(GetStatusResponse.newBuilder().setVersion(Version.VERSION).build());
  }

  @Override
  public Future<EncryptResponse> encrypt(EncryptRequest request) {
    int length = request.getPlaintext().size();
    if (length == 0 || length > MAX_PLAINTEXT_LENGTH) {
      return Future.failedFuture(new StatusException(GrpcStatus.INVALID_ARGUMENT, "The plaintext has " + length
          + " bytes, not 1 to " + MAX_PLAINTEXT_LENGTH + "."));
    }
    return keyset.encrypt(request.getPlaintext().toByteArray())
        .map(ciphertext -> EncryptResponse.newBuilder().setCiphertext(ByteString.copyFrom(ciphertext)).build());
  }

  @Override
  public Future<DecryptResponse> decrypt(DecryptRequest request) {
    return keyset.decrypt(request.getCiphertext().toByteArray())
        .map(plaintext -> DecryptResponse.newBuilder().setPlaintext(ByteString.copyFrom(plaintext)).build())
        .recover(failure -> Future.failedFuture(failure instanceof GeneralSecurityException
            ? new StatusException(GrpcStatus.INVALID_ARGUMENT, "The ciphertext was changed, or another key made it.")
            : failure));
  }
}
