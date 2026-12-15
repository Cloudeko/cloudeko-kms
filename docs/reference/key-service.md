# Key service

The service serves the gRPC service `cloudeko.kms.v1.KeyService`, defined in
[service.proto](../../proto/cloudeko/kms/v1/service.proto). Any program that can connect to the socket can call it.

## Calls

| Call        | Request field     | Response field    | What it does                                    |
| ----------- | ----------------- | ----------------- | ----------------------------------------------- |
| `GetStatus` | None              | `version`         | Returns the version of the service              |
| `Encrypt`   | `plaintext`       | `ciphertext`      | Encrypts a data key with the key of the service |
| `Decrypt`   | `ciphertext`      | `plaintext`       | Decrypts what `Encrypt` returned                |

The service opens its socket only after it has read its key. When `GetStatus` returns, the service is ready.

## Errors

| Call      | Status             | Message                                                | When                                                     |
| --------- | ------------------ | ------------------------------------------------------ | -------------------------------------------------------- |
| `Encrypt` | `INVALID_ARGUMENT` | `The plaintext has <N> bytes, not 1 to 64.`            | The plaintext has 0 bytes or more than 64 bytes          |
| `Decrypt` | `INVALID_ARGUMENT` | `The ciphertext was changed, or another key made it.`  | The ciphertext was changed, cut short or made longer, or another key made it, also when its key ID was changed to match |

An error never contains a plaintext or a ciphertext.

## Limits

| Limit                         | Value                            |
| ----------------------------- | -------------------------------- |
| Plaintext of `Encrypt`        | 1 to 64 bytes                    |
| Ciphertext of `Decrypt`       | The plaintext plus 33 bytes      |
| Path of the socket, on Linux  | At most 106 bytes                |
