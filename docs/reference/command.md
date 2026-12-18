# Command

```sh
cloudeko-kms <DATA_DIR> <SOCKET>
```

| Argument     | What it is                                                                       |
| ------------ | -------------------------------------------------------------------------------- |
| `<DATA_DIR>` | The folder of the key. The service creates it when it is missing                 |
| `<SOCKET>`   | The path of the Unix domain socket to serve on. Its folder must exist            |

The service runs until it gets `SIGINT` or `SIGTERM`. A second signal while it stops ends it at once.

## Files

| File                    | What it is                                                                     |
| ----------------------- | ------------------------------------------------------------------------------ |
| `<DATA_DIR>/keyset.json` | The key. The service writes it once, at its first start, and never changes it |
| `<SOCKET>`              | The socket. The service deletes a file left at this path before it starts, and deletes the socket when it stops |

## Exit codes

| Code | When                                         |
| ---- | -------------------------------------------- |
| `0`  | The service stopped after a signal           |
| `1`  | The service cannot start                     |
| `2`  | The arguments are not two paths              |
| `128` plus the number of the signal | A second signal came while the service stopped |

## Start errors

When the service cannot start, it prints one of these errors to the standard error stream and exits with `1`.
`<REASON>` is the error of the operating system or of the keyset, such as `No such file or directory`:

| Error                                                   | Cause                                                       |
| ------------------------------------------------------- | ----------------------------------------------------------- |
| `Data folder '<DATA_DIR>' cannot be created: <REASON>`        | `<DATA_DIR>` is a file, or its parent folder cannot be written |
| `Keyset file '<DATA_DIR>/keyset.json' cannot be opened: <REASON>` | The file is not a keyset of AES-GCM keys, or it cannot be read or written |
| `Socket '<SOCKET>' cannot be opened: <REASON>`                | The folder of the socket is missing, or the path has more than 106 bytes on Linux |

A crash during the first start can leave a `keyset.json` that is cut off. The next start then fails with the keyset
error. Delete the file to start again with a new key. Do this only when the service has not encrypted a data key
yet.
