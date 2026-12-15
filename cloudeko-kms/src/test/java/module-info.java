open module dev.cloudeko.kms.tests {

  requires com.google.crypto.tink;
  requires dev.cloudeko.kms;
  requires dev.cloudeko.kms.api;
  requires io.vertx.grpc.client;
  requires io.vertx.grpc.common;
  requires org.assertj.core;
  requires org.junit.jupiter.api;
  requires org.junit.jupiter.params;
}
