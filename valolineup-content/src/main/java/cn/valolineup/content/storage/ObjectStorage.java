package cn.valolineup.content.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * 极简 S3 客户端：lite 档直连 SeaweedFS 的匿名 S3 接口。
 * full 档可替换为 MinIO SDK（同为 S3 协议），业务侧只依赖 put()。
 */
@Component
public class ObjectStorage {

    private static final Logger log = LoggerFactory.getLogger(ObjectStorage.class);

    @Value("${app.storage.endpoint:http://127.0.0.1:8333}")
    private String endpoint;

    @Value("${app.storage.bucket:valolineup}")
    private String bucket;

    @Value("${app.storage.public-base:http://127.0.0.1:8333}")
    private String publicBase;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public String put(String key, byte[] bytes, String contentType) {
        try {
            ensureBucket();
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint + "/" + bucket + "/" + key))
                    .timeout(Duration.ofSeconds(20))
                    .header("Content-Type", contentType)
                    .PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                throw new IllegalStateException("S3 返回 " + res.statusCode());
            }
            return publicBase + "/" + bucket + "/" + key;
        } catch (InterruptedException e) {
            // 只有中断才需要恢复中断标记，IO 异常恢复标记会污染后续请求
            Thread.currentThread().interrupt();
            log.error("upload interrupted: {}", e.getMessage());
            throw new IllegalStateException("图片存储失败，请稍后再试", e);
        } catch (IOException e) {
            log.error("upload failed: {}", e.getMessage());
            throw new IllegalStateException("图片存储失败，请稍后再试", e);
        }
    }

    private void ensureBucket() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint + "/" + bucket))
                    .timeout(Duration.ofSeconds(10))
                    .PUT(HttpRequest.BodyPublishers.noBody())
                    .build();
            http.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignore) {
            // 桶已存在时 S3 会返回 409，忽略即可
        }
    }
}
