module dev.cloudeko.kms.api {

  requires transitive com.google.protobuf;
  requires transitive io.vertx.core;
  requires static io.vertx.grpc.client;
  requires static io.vertx.grpc.common;
  requires static io.vertx.grpc.server;
  requires static io.vertx.codegen.api;

  exports dev.cloudeko.kms.api.v1;
}
