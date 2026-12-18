# Cloudeko KMS

A key management service: one key that encrypts and decrypts data keys over gRPC, on a Unix domain socket. A program
encrypts its data with a data key of its own, and sends only the data key to the service. The key of the service
never leaves it.

## Get started

Start the service with its data folder and the path of its socket:

```sh
cloudeko-kms /var/lib/cloudeko/kms /var/lib/cloudeko/kms/kms.sock
```

The service makes its key in `/var/lib/cloudeko/kms/keyset.json` the first time it starts, and serves
`cloudeko.kms.v1.KeyService` on the socket:

| Call        | What it does                         |
| ----------- | ------------------------------------ |
| `GetStatus` | Returns the version of the service   |
| `Encrypt`   | Encrypts a data key of 1 to 64 bytes |
| `Decrypt`   | Decrypts what `Encrypt` returned     |

Each release has the native binary for Linux on x64 and arm64, Windows on x64 and macOS on arm64, in an archive
with the binary at its top level: `cloudeko-kms-linux-x64.tar.gz`, `cloudeko-kms-linux-arm64.tar.gz`,
`cloudeko-kms-windows-x64.zip` and `cloudeko-kms-macos-arm64.tar.gz`.

## Modules

| Module             | What it has                                                          |
| ------------------ | -------------------------------------------------------------------- |
| `cloudeko-kms-api` | The protocol in [proto/](proto/), and its Java messages and Vert.x gRPC stubs |
| `cloudeko-kms`     | The service and its native binary                                    |

## Documentation

- Concept: [Envelope encryption](docs/concepts/envelope-encryption.md)
- How to: [Call the service from Java](docs/how-to/call-the-service-from-java.md)
- How to: [Build the native image](docs/how-to/build-the-native-image.md)
- Reference: [Key service](docs/reference/key-service.md)
- Reference: [Command](docs/reference/command.md)

## Run the tests

Java 25 and Maven 3.9 or later:

```sh
mvn verify
```

## License

[Apache License 2.0](LICENSE)
