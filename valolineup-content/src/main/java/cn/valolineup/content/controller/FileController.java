package cn.valolineup.content.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.content.storage.ObjectStorage;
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

    private static final long MAX_SIZE = 5 * 1024 * 1024L;

    private final ObjectStorage storage;

    public FileController(ObjectStorage storage) {
        this.storage = storage;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> upload(@RequestParam("file") MultipartFile file,
                                                   @RequestParam(value = "imgType", required = false) String imgType) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请选择图片");
        }
        if (file.getSize() > MAX_SIZE) {
            throw new BizException(ErrorCode.UPLOAD_TOO_LARGE, "图片不能超过 5MB");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        if (!name.endsWith(".jpg") && !name.endsWith(".jpeg") && !name.endsWith(".png") && !name.endsWith(".webp")) {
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
