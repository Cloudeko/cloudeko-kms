module dev.cloudeko.kms {

  requires com.google.crypto.tink;
  requires dev.cloudeko.kms.api;
  requires io.vertx.grpc.common;
  requires io.vertx.grpc.server;
  requires jdk.unsupported;

  exports dev.cloudeko.kms;
}
