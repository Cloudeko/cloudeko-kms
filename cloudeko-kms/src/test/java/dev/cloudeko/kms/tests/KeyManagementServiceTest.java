package dev.cloudeko.kms.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.crypto.tink.InsecureSecretKeyAccess;
import com.google.crypto.tink.KeysetHandle;
import com.google.crypto.tink.TinkJsonProtoKeysetFormat;
import com.google.crypto.tink.mac.MacConfig;
import com.google.crypto.tink.mac.PredefinedMacParameters;
import com.google.protobuf.ByteString;
import dev.cloudeko.kms.KeyManagementService;
import dev.cloudeko.kms.api.v1.DecryptRequest;
import dev.cloudeko.kms.api.v1.DecryptResponse;
import dev.cloudeko.kms.api.v1.EncryptRequest;
import dev.cloudeko.kms.api.v1.EncryptResponse;
import dev.cloudeko.kms.api.v1.GetStatusRequest;
import dev.cloudeko.kms.api.v1.KeyServiceGrpcClient;
import io.vertx.core.Future;
import io.vertx.core.net.SocketAddress;
import io.vertx.grpc.client.GrpcClient;
import io.vertx.grpc.client.InvalidStatusException;
import io.vertx.grpc.common.GrpcStatus;
import java.io.IOException;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class KeyManagementServiceTest extends VertxTest {

  private static final ByteString DATA_KEY = ByteString.copyFromUtf8("a-made-up-data-key-of-32-bytes!!");

  @TempDir
  private Path folder;

  private String deploymentId;

  @Nested
  class Status {

    @Test
    void returnsTheVersionOfTheService() throws TimeoutException {
      KeyServiceGrpcClient client = start();

      String version = client.getStatus(GetStatusRequest.getDefaultInstance()).await(TIMEOUT).getVersion();

      assertThat(version).matches("\\d+\\.\\d+\\.\\d+(-SNAPSHOT)?");
    }

    @Test
    void failsOnceTheServiceIsUndeployed() throws TimeoutException {
      KeyServiceGrpcClient client = start();

      vertx.undeploy(deploymentId).await(TIMEOUT);

      assertThat(folder.resolve("kms.sock")).doesNotExist();
      assertThatThrownBy(() -> client.getStatus(GetStatusRequest.getDefaultInstance()).await(TIMEOUT))
          .isInstanceOf(SocketException.class);
    }
  }

  @Nested
  class Encrypt {

    @ParameterizedTest
    @ValueSource(ints = { 1, 32, 64 })
    void encryptsAPlaintextOf(int length) throws TimeoutException {
      KeyServiceGrpcClient client = start();
      ByteString plaintext = ByteString.copyFrom(new byte[length]);

      ByteString ciphertext = encrypt(client, plaintext);

      assertThat(ciphertext.size()).isEqualTo(5 + 12 + length + 16);
      assertThat(decrypt(client, ciphertext)).isEqualTo(plaintext);
    }

    @Test
    void encryptsTheSameDataKeyDifferentlyEachTime() throws TimeoutException {
      KeyServiceGrpcClient client = start();

      ByteString first = encrypt(client, DATA_KEY);
      ByteString second = encrypt(client, DATA_KEY);

      assertThat(first).isNotEqualTo(second);
      assertThat(first.substring(0, 5)).isEqualTo(second.substring(0, 5));
    }

    @Test
    void encryptsManyDataKeysAtOnce() throws TimeoutException {
      KeyServiceGrpcClient client = start();
      List<ByteString> plaintexts = IntStream.range(0, 200).mapToObj(i -> ByteString.copyFromUtf8("data key " + i))
          .toList();

      List<ByteString> ciphertexts = Future.all(plaintexts.stream()
          .map(plaintext -> client.encrypt(EncryptRequest.newBuilder().setPlaintext(plaintext).build())).toList())
          .await(TIMEOUT).<EncryptResponse> list().stream()
          .map(response -> response.getCiphertext()).toList();

      assertThat(ciphertexts).doesNotHaveDuplicates();
      for (int i = 0; i < plaintexts.size(); i++) {
        assertThat(decrypt(client, ciphertexts.get(i))).isEqualTo(plaintexts.get(i));
      }
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 65, 4096 })
    void failsWithAPlaintextOf(int length) throws TimeoutException {
      KeyServiceGrpcClient client = start();

      Future<?> call = client.encrypt(EncryptRequest.newBuilder().setPlaintext(ByteString.copyFrom(new byte[length]))
          .build());

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }
  }

  @Nested
  class Decrypt {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        the version of its prefix | 0
        its key ID                | 3
        its nonce                 | 10
        its encrypted data key    | 30
        its tag                   | 64
        """)
    void failsWithACiphertextChangedIn(String part, int offset) throws TimeoutException {
      KeyServiceGrpcClient client = start();
      byte[] ciphertext = encrypt(client, DATA_KEY).toByteArray();
      ciphertext[offset] ^= 1;

      Future<?> call = decryptCall(client, ByteString.copyFrom(ciphertext));

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 5, 17, 32, 64 })
    void failsWithACiphertextCutTo(int length) throws TimeoutException {
      KeyServiceGrpcClient client = start();
      ByteString ciphertext = encrypt(client, DATA_KEY);

      Future<?> call = decryptCall(client, ciphertext.substring(0, length));

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }

    @Test
    void failsWithACiphertextWithAByteAppended() throws TimeoutException {
      KeyServiceGrpcClient client = start();
      ByteString ciphertext = encrypt(client, DATA_KEY);

      Future<?> call = decryptCall(client, ciphertext.concat(ByteString.copyFrom(new byte[1])));

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }

    @Test
    void failsWithACiphertextOfAnotherKey() throws TimeoutException {
      KeyServiceGrpcClient other = start(folder.resolve("other"), folder.resolve("other.sock"));
      ByteString ciphertext = encrypt(other, DATA_KEY);
      KeyServiceGrpcClient client = start();

      Future<?> call = decryptCall(client, ciphertext);

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }

    @Test
    void failsWithACiphertextOfAnotherKeyUnderTheIdOfItsOwnKey() throws TimeoutException {
      KeyServiceGrpcClient other = start(folder.resolve("other"), folder.resolve("other.sock"));
      byte[] foreign = encrypt(other, DATA_KEY).toByteArray();
      KeyServiceGrpcClient client = start();
      byte[] own = encrypt(client, DATA_KEY).toByteArray();
      System.arraycopy(own, 0, foreign, 0, 5);

      Future<?> call = decryptCall(client, ByteString.copyFrom(foreign));

      assertStatus(call, GrpcStatus.INVALID_ARGUMENT);
    }
  }

  @Nested
  class Restart {

    @Test
    void decryptsWhatItEncryptedBeforeTheRestart() throws TimeoutException {
      KeyServiceGrpcClient client = start();
      ByteString ciphertext = encrypt(client, DATA_KEY);

      vertx.undeploy(deploymentId).await(TIMEOUT);
      client = start();

      assertThat(decrypt(client, ciphertext)).isEqualTo(DATA_KEY);
    }

    @Test
    void leavesItsKeysetFileAsItWas() throws TimeoutException, IOException {
      start();
      byte[] keyset = Files.readAllBytes(keysetFile());

      vertx.undeploy(deploymentId).await(TIMEOUT);
      start();

      assertThat(keysetFile()).hasBinaryContent(keyset);
    }

    @Test
    void replacesAFileLeftAtThePathOfItsSocket() throws TimeoutException, IOException {
      Files.writeString(folder.resolve("kms.sock"), "left by a crash");

      KeyServiceGrpcClient client = start();

      assertThat(decrypt(client, encrypt(client, DATA_KEY))).isEqualTo(DATA_KEY);
    }
  }

  @Nested
  class Start {

    @Test
    void createsItsDataFolderAndAKeysetOfOneKey() throws TimeoutException, IOException {
      start();

      assertThat(Files.readString(keysetFile())).contains("\"primaryKeyId\"").containsOnlyOnce("\"keyId\"");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
        an empty file                | ``
        JSON cut off by a crash      | `{"primaryKeyId":`
        a JSON array                 | `[]`
        text that is not JSON        | `not a keyset`
        a keyset without keys        | `{"primaryKeyId":1,"key":[]}`
        """)
    void failsWithAKeysetFileOf(String content, String json) throws IOException {
      Files.createDirectories(keysetFile().getParent());
      Files.writeString(keysetFile(), json);

      assertThatThrownBy(KeyManagementServiceTest.this::start)
          .hasMessageStartingWith("Keyset file '" + keysetFile() + "' cannot be opened: ");
      assertThat(keysetFile()).hasContent(json);
    }

    @Test
    void failsWithAKeysetOfKeysThatDoNotEncrypt() throws IOException, GeneralSecurityException {
      MacConfig.register();
      String json = TinkJsonProtoKeysetFormat.serializeKeyset(
          KeysetHandle.generateNew(PredefinedMacParameters.HMAC_SHA256_256BITTAG), InsecureSecretKeyAccess.get());
      Files.createDirectories(keysetFile().getParent());
      Files.writeString(keysetFile(), json);

      assertThatThrownBy(KeyManagementServiceTest.this::start)
          .hasMessageStartingWith("Keyset file '" + keysetFile() + "' cannot be opened: ");
    }

    @Test
    void failsWhenItsKeysetFileIsAFolder() throws IOException {
      Files.createDirectories(keysetFile());

      assertThatThrownBy(KeyManagementServiceTest.this::start)
          .hasMessageStartingWith("Keyset file '" + keysetFile() + "' cannot be opened: ");
    }

    @Test
    void failsWhenItsDataFolderIsAFile() throws IOException {
      Files.writeString(folder.resolve("data"), "a file");

      assertThatThrownBy(KeyManagementServiceTest.this::start)
          .hasMessageStartingWith("Data folder '" + folder.resolve("data") + "' cannot be created: ");
    }

    @Test
    void failsWhenTheFolderOfItsSocketIsMissing() {
      Path socket = folder.resolve("missing/kms.sock");

      assertThatThrownBy(() -> start(folder.resolve("data"), socket))
          .hasMessageStartingWith("Socket '" + socket + "' cannot be opened: ");
    }

    @ParameterizedTest
    @EnabledOnOs(OS.LINUX)
    @CsvSource({ "106, false", "107, true", "200, true" })
    void failsWithASocketPathOfMoreThan106Bytes(int length, boolean fails) throws TimeoutException {
      Path socket = folder.resolve("s".repeat(length - folder.toString().length() - 1));

      if (fails) {
        assertThatThrownBy(() -> start(folder.resolve("data"), socket))
            .hasMessage("Socket '" + socket + "' cannot be opened: Unix domain path too long");
      } else {
        assertThat(decrypt(start(folder.resolve("data"), socket), encrypt(start(), DATA_KEY))).isEqualTo(DATA_KEY);
      }
    }
  }

  private KeyServiceGrpcClient start() throws TimeoutException {
    return start(folder.resolve("data"), folder.resolve("kms.sock"));
  }

  private KeyServiceGrpcClient start(Path data, Path socket) throws TimeoutException {
    deploymentId = vertx.deployVerticle(KeyManagementService.create(data, socket)).await(TIMEOUT);
    return KeyServiceGrpcClient.create(GrpcClient.client(vertx), SocketAddress.domainSocketAddress(socket.toString()));
  }

  private Path keysetFile() {
    return folder.resolve("data/keyset.json");
  }

  private ByteString encrypt(KeyServiceGrpcClient client, ByteString plaintext) throws TimeoutException {
    return client.encrypt(EncryptRequest.newBuilder().setPlaintext(plaintext).build()).await(TIMEOUT).getCiphertext();
  }

  private ByteString decrypt(KeyServiceGrpcClient client, ByteString ciphertext) throws TimeoutException {
    return decryptCall(client, ciphertext).await(TIMEOUT).getPlaintext();
  }

  private Future<DecryptResponse> decryptCall(KeyServiceGrpcClient client,
      ByteString ciphertext) {
    return client.decrypt(DecryptRequest.newBuilder().setCiphertext(ciphertext).build());
  }

  private void assertStatus(Future<?> call, GrpcStatus status) {
    assertThatThrownBy(() -> call.await(TIMEOUT)).isInstanceOfSatisfying(InvalidStatusException.class,
        failure -> assertThat(failure.actualStatus()).isEqualTo(status));
  }
}
