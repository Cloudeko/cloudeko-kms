# Call the service from Java

A Java program calls the service through `KeyServiceGrpcClient`, a Vert.x gRPC client.

1. Import the Vert.x BOM `io.vertx:vertx-dependencies` 5.2.1 or later, which sets the version of
   `vertx-grpc-client`, and add the dependencies:

   <!-- x-release-please-released-start-version -->
   ```xml
   <dependency>
     <groupId>dev.cloudeko</groupId>
     <artifactId>cloudeko-kms-api</artifactId>
     <version>0.1.2</version>
   </dependency>
   <dependency>
     <groupId>io.vertx</groupId>
     <artifactId>vertx-grpc-client</artifactId>
   </dependency>
   ```
   <!-- x-release-please-released-end -->

2. In a named module, require both:

   ```java
   requires dev.cloudeko.kms.api;
   requires io.vertx.grpc.client;
   ```

3. Create the client on the socket of the service, encrypt a new data key, and decrypt it again:

   ```java
   import com.google.protobuf.ByteString;
   import dev.cloudeko.kms.api.v1.DecryptRequest;
   import dev.cloudeko.kms.api.v1.EncryptRequest;
   import dev.cloudeko.kms.api.v1.KeyServiceGrpcClient;
   import io.vertx.core.Vertx;
   import io.vertx.core.net.SocketAddress;
   import io.vertx.grpc.client.GrpcClient;
   import javax.crypto.KeyGenerator;

   Vertx vertx = Vertx.vertx();
   KeyServiceGrpcClient keys = KeyServiceGrpcClient.create(GrpcClient.client(vertx),
       SocketAddress.domainSocketAddress("/var/lib/cloudeko/kms/kms.sock"));

   KeyGenerator generator = KeyGenerator.getInstance("AES");
   generator.init(256);
   ByteString dataKey = ByteString.copyFrom(generator.generateKey().getEncoded());

   keys.encrypt(EncryptRequest.newBuilder().setPlaintext(dataKey).build())
       .compose(encrypted -> keys.decrypt(DecryptRequest.newBuilder().setCiphertext(encrypted.getCiphertext()).build()))
       .onSuccess(decrypted -> System.out.println(decrypted.getPlaintext().equals(dataKey)));
   ```

A call that fails with a gRPC status fails its future with `InvalidStatusException`. Its `actualStatus()` returns
the status, as [Key service](../reference/key-service.md#errors) lists them.
