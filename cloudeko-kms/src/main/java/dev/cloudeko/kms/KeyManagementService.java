package dev.cloudeko.kms;

import dev.cloudeko.kms.impl.KeyManagementServiceImpl;
import io.vertx.core.Deployable;
import java.nio.file.Path;

/**
 * The key service: one key that encrypts and decrypts the data keys of its callers, served as
 * {@code cloudeko.kms.v1.KeyService} on a Unix domain socket. The key never leaves the service. Its callers send only
 * data keys, never their data.
 *
 * <h2><a id="key">The key</a></h2>
 *
 * <p>
 * The key is one AES-256-GCM key, in the JSON file {@code keyset.json} of the data folder. The first deployment makes
 * it, in one write that fails when the file exists, and no deployment replaces it. A write that a crash cuts off
 * leaves a file that is not a keyset, and the next deployment fails and names the file. The file has the key in plain
 * text. When it is lost, every data key that the service encrypted is lost with it.
 *
 * <h2><a id="lifecycle">Deploying and undeploying</a></h2>
 *
 * <p>
 * Deploying the service runs these steps in order, and stops at the first that fails:
 * <ol>
 * <li>It creates the data folder when it is missing.</li>
 * <li>It opens the {@linkplain ##key key}, or makes it when {@code keyset.json} is missing.</li>
 * <li>It deletes a file at the path of the socket, such as the socket of a run that crashed, and opens the
 * socket.</li>
 * </ol>
 * The service opens its socket only once it has its key, so a caller that connects gets a service that is ready.
 * Undeploying it closes the socket and deletes its file. Every program that can connect to the socket can call the
 * service.
 *
 * <h2><a id="threads">Threads</a></h2>
 *
 * <p>
 * Reading and writing files, encrypting and decrypting run on worker threads, never on an event loop. Calls run at the
 * same time, and no call waits for another.
 *
 * @apiNote The command {@code cloudeko-kms} deploys the service, and undeploys it on {@code SIGTERM}:
 *
 * <pre>{@code
 * vertx.deployVerticle(KeyManagementService.create(Path.of("/var/lib/cloudeko/kms"),
 *     Path.of("/var/lib/cloudeko/kms/kms.sock")));
 * }</pre>
 *
 * @see Main
 */
public interface KeyManagementService extends Deployable {

  /**
   * Creates the key service. A failed deployment never changes a {@code keyset.json} that exists. Deploying it
   * fails with:
   * <ul>
   * <li>{@link io.vertx.core.file.FileSystemException} naming the data folder when it cannot be created, such as when
   * it is a file</li>
   * <li>{@link io.vertx.core.file.FileSystemException} naming {@code keyset.json} when it cannot be read or written,
   * or is not a keyset of AES-GCM keys</li>
   * <li>{@link java.net.SocketException} naming the socket when its folder is missing, when its path has more than
   * 106 bytes on Linux, or when it cannot be opened</li>
   * </ul>
   *
   * @param dataDirectory the folder of the key, which the service creates when it is missing
   * @param socket the path of the Unix domain socket, in a folder that exists
   * @return the key service, not deployed yet
   * @throws NullPointerException when an argument is {@code null}
   */
  static KeyManagementService create(Path dataDirectory, Path socket) {
    return new KeyManagementServiceImpl(dataDirectory, socket);
  }
}
