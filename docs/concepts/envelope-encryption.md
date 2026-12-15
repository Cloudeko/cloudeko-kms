# Envelope encryption

Cloudeko KMS stores one key and never gives it out. A program that encrypts data does not send the data to the
service. It makes a data key of its own, encrypts the data with it, and sends only the data key to the service. The
service returns the data key encrypted, and the program stores that next to the data. This is envelope encryption.

## Write data

1. The program makes a random data key, such as a 256-bit AES key.
2. It encrypts its data with the data key.
3. It calls `Encrypt` with the data key, and stores the ciphertext that `Encrypt` returns.
4. It removes the data key from memory.

## Read data

1. The program reads the ciphertext of the data key.
2. It calls `Decrypt` with the ciphertext, and gets the data key back.
3. It decrypts its data with the data key.

## Why the plaintext is at most 64 bytes

`Encrypt` accepts a plaintext of 1 to 64 bytes. A data key has 16 to 64 bytes, so the limit fits every data key.
Because of the limit, no program can use the service to encrypt its data directly.

## The key

The service makes its key the first time it starts, and stores it in `<DATA_DIR>/keyset.json`. The key is an
AES-256-GCM key. The file is a keyset in the JSON format of [Tink](https://developers.google.com/tink), the
cryptography library of the service. The service never replaces the key.

The file contains the key in plain text. Anyone who can read the file can decrypt every data key. Anyone who deletes
the file loses every data key the service encrypted, and with them all the data those keys encrypted. Back the file
up as you back up the data.

## The ciphertext

A ciphertext has 33 bytes more than its plaintext:

| Bytes | Content                                            |
| ----- | -------------------------------------------------- |
| 1     | `0x01`, the version of the format                  |
| 4     | The ID of the key that made the ciphertext         |
| 12    | A random nonce, new for each call of `Encrypt`     |
| 1 to 64 | The encrypted plaintext                          |
| 16    | The tag, which `Decrypt` checks before it returns  |

Because the nonce is new for each call, the same data key gives a different ciphertext each time. When any byte of
a ciphertext changes, `Decrypt` fails.
