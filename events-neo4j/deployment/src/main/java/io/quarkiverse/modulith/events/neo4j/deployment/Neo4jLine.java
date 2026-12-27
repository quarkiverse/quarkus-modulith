package io.quarkiverse.modulith.events.neo4j.deployment;

import java.util.List;

import io.quarkus.deployment.builditem.nativeimage.RuntimeInitializedClassBuildItem;

/**
 * What the Neo4j extension needs on this Quarkus line. The Quarkiverse Neo4j extension initializes Netty's TLS
 * package at run time, so every class that keeps one of its objects in a static field has to be deferred too, or a
 * native build fails with that object in the image heap:
 * <ul>
 * <li>Vert.x 5 {@code SslContextManager} keeps a map of {@code ClientAuth} values.</li>
 * <li>Netty {@code AbstractHttp2StreamChannel} keeps a visitor holding {@code SslCloseCompletionEvent.SUCCESS}. The
 * class becomes reachable with Vert.x 5.2.4.</li>
 * </ul>
 */
final class Neo4jLine {

    static final String SSL_CONTEXT_MANAGER = "io.vertx.core.internal.tls.SslContextManager";
    static final String HTTP2_STREAM_CHANNEL = "io.netty.handler.codec.http2.AbstractHttp2StreamChannel";

    private Neo4jLine() {
    }

    static List<RuntimeInitializedClassBuildItem> runtimeInitializedClasses() {
        return List.of(new RuntimeInitializedClassBuildItem(SSL_CONTEXT_MANAGER),
                new RuntimeInitializedClassBuildItem(HTTP2_STREAM_CHANNEL));
    }
}
