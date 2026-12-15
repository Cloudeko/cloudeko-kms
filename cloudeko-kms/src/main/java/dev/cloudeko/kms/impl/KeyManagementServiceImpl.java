package dev.cloudeko.kms.impl;

import dev.cloudeko.kms.KeyManagementService;
import dev.cloudeko.kms.api.v1.KeyServiceGrpcService;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.file.FileSystemException;
import io.vertx.core.net.SocketAddress;
import io.vertx.grpc.server.GrpcServer;
import java.net.SocketException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * The {@link KeyManagementService} over a {@link KeysetFile} and a Vert.x gRPC server on a Unix domain socket.
 */
public final class KeyManagementServiceImpl implements KeyManagementService {

  private static final System.Logger LOGGER = System.getLogger(KeyManagementServiceImpl.class.getName());

  private final Path dataDirectory;
  private final Path socket;

  public KeyManagementServiceImpl(Path dataDirectory, Path socket) {
    this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    this.socket = Objects.requireNonNull(socket, "socket");
  }

  @Override
  public Future<?> deploy(Context context) {
    Vertx vertx = context.owner();
    return vertx.executeBlocking(() -> Files.createDirectories(dataDirectory))
        .recover(failure -> Future.failedFuture(new FileSystemException("Data folder '" + dataDirectory
            + "' cannot be created: " + failure.getMessage(), failure)))
        .compose(_ -> new KeysetFile(vertx, dataDirectory.resolve("keyset.json")).open())
        .compose(keyset -> vertx.executeBlocking(() -> Files.deleteIfExists(socket))
            .compose(_ -> vertx.createHttpServer()
                .requestHandler(GrpcServer.server(vertx).addService(KeyServiceGrpcService.of(new KeyServiceImpl(
                    keyset))))
                .listen(SocketAddress.domainSocketAddress(socket.toString())))
            .recover(failure -> Future.failedFuture(new SocketException("Socket '" + socket + "' cannot be opened: "
                + failure.getMessage(), failure))))
        .onSuccess(_ -> LOGGER.log(System.Logger.Level.INFO, () -> "The key service listens on '" + socket + "'."));
  }
}
