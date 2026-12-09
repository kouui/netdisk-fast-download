package cn.qaiu.parser.impl;

import cn.qaiu.WebClientVertxInit;
import cn.qaiu.entity.FileInfo;
import cn.qaiu.parser.IPanTool;
import cn.qaiu.parser.ParserCreate;
import cn.qaiu.util.CommonUtils;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import org.junit.Assume;
import org.junit.Test;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * 未配置 Cookie 时，夸克对非图片文件返回 31001（pc web guest only allows single image），
 * 解析应回退到 H5 预览签发的公开地址。
 * 默认不跑，需要指定一个只含非图片小文件的分享：
 * mvn -pl parser -DskipTests=false -Dquark.live=true -Dquark.shareUrl=https://pan.quark.cn/s/xxx \
 *     -Dtest=QkToolGuestH5FallbackLiveTest test
 */
public class QkToolGuestH5FallbackLiveTest {

    @Test
    public void guestFallsBackToH5ForParseAndParseById() throws Exception {
        String shareUrl = System.getProperty("quark.shareUrl", "");
        Assume.assumeTrue("set -Dquark.live=true to call Quark", Boolean.getBoolean("quark.live"));
        Assume.assumeFalse("set -Dquark.shareUrl", shareUrl.isBlank());
        Vertx vertx = Vertx.vertx();
        WebClientVertxInit.init(vertx);
        try {
            IPanTool tool = ParserCreate.fromShareUrl(shareUrl).createTool();
            String url = tool.parse().toCompletionStage().toCompletableFuture().get(90, TimeUnit.SECONDS);
            assertTrue("parse() should return a public h5 url, got " + url, url.contains("dl-c-"));

            FileInfo file = firstFile(shareUrl, null, 0);
            Assume.assumeTrue("no file found in share", file != null);
            String parserUrl = file.getParserUrl();
            String param = parserUrl.substring(parserUrl.lastIndexOf('/') + 1).split("\\?")[0];
            ParserCreate child = ParserCreate.fromShareUrl(shareUrl);
            child.getShareLinkInfo().getOtherParam().put("paramJson",
                    new JsonObject(CommonUtils.urlBase64Decode(param)));
            String byId = child.createTool().parseById()
                    .toCompletionStage().toCompletableFuture().get(90, TimeUnit.SECONDS);
            assertTrue("parseById() should return a public h5 url, got " + byId, byId.contains("dl-c-"));
            assertFalse(byId.contains("dl-guest"));
        } finally {
            vertx.close().toCompletionStage().toCompletableFuture().get(15, TimeUnit.SECONDS);
        }
    }

    private static FileInfo firstFile(String shareUrl, String dirId, int depth) throws Exception {
        ParserCreate pc = ParserCreate.fromShareUrl(shareUrl);
        if (dirId != null) {
            pc.getShareLinkInfo().getOtherParam().put("dirId", dirId);
        }
        List<FileInfo> list = pc.createTool().parseFileList()
                .toCompletionStage().toCompletableFuture().get(90, TimeUnit.SECONDS);
        for (FileInfo f : list) {
            if ("file".equals(f.getFileType()) && f.getSize() != null && f.getSize() > 0) {
                return f;
            }
        }
        if (depth >= 3) {
            return null;
        }
        for (FileInfo f : list) {
            if ("folder".equals(f.getFileType())) {
                FileInfo found = firstFile(shareUrl, f.getFileId(), depth + 1);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}
