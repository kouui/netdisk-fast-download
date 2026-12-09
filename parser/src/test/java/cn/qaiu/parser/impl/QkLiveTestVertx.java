package cn.qaiu.parser.impl;

import cn.qaiu.WebClientVertxInit;
import io.vertx.core.Vertx;

/**
 * 夸克在线测试共用的 Vertx。
 * PanBase 的共享 WebClient 绑定在第一次初始化的 Vertx 上，且不会随 WebClientVertxInit.init() 重建；
 * 任何一个测试关闭 Vertx 都会让同一 JVM 里后续的测试拿到已关闭的 client。
 * 因此这里只创建一次、不关闭，随 JVM 退出释放。
 */
final class QkLiveTestVertx {
    private static Vertx vertx;

    private QkLiveTestVertx() {
    }

    static synchronized Vertx get() {
        if (vertx == null) {
            vertx = Vertx.vertx();
            WebClientVertxInit.init(vertx);
        }
        return vertx;
    }
}
