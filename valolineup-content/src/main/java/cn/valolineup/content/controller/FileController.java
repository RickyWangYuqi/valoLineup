package cn.valolineup.content.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.content.storage.ObjectStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private static final Logger log = LoggerFactory.getLogger(FileController.class);
    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    private final ObjectStorage storage;

    public FileController(ObjectStorage storage) {
        this.storage = storage;
    }

    // 浏览器先拦截的文件没有上传。只记录固定原因，与服务端实际收到的文件分开统计。
    @PostMapping("/rejections")
    public ApiResponse<Void> reportRejection(@RequestParam("reason") String reason) {
        switch (reason) {
            case "size", "empty", "format", "count" ->
                log.warn("upload_rejected source=browser reason={}", reason);
            default -> throw new BizException(ErrorCode.PARAM_INVALID, "未知的图片校验原因");
        }
        return ApiResponse.ok();
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(value = "imgType", required = false) String imgType) {
        if (file == null || file.isEmpty()) {
            log.warn("upload_rejected source=server reason=empty");
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择图片");
        }
        if (file.getSize() > MAX_SIZE) {
            log.warn("upload_rejected source=server reason=size bytes={} limit={}", file.getSize(), MAX_SIZE);
            throw new BizException(ErrorCode.UPLOAD_TOO_LARGE, "图片不能超过 5MB");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".jpg") && !name.endsWith(".jpeg") && !name.endsWith(".png") && !name.endsWith(".webp")) {
            log.warn("upload_rejected source=server reason=format");
            throw new BizException(ErrorCode.PARAM_INVALID, "只支持 jpg / png / webp");
        }
        String ext = name.substring(name.lastIndexOf('.') + 1);
        String key = "submissions/" + LocalDate.now() + "/" + UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            String url = storage.put(key, file.getBytes(), file.getContentType() == null ? "image/jpeg" : file.getContentType());
            Map<String, Object> data = new HashMap<>();
            data.put("objectKey", key);
            data.put("url", url);
            data.put("imgType", imgType);
            return ApiResponse.ok(data);
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "读取上传文件失败");
        }
    }
}
