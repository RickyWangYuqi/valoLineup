package cn.valolineup.interaction.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.interaction.service.CollectionService;
import cn.valolineup.interaction.vo.GroupVO;
import cn.valolineup.interaction.vo.ItemVO;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/collections")
public class CollectionController {

    private final CollectionService collectionService;

    public CollectionController(CollectionService collectionService) {
        this.collectionService = collectionService;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> groups(@RequestHeader("X-User-Id") Long userId) {
        return ApiResponse.ok(collectionService.groups(userId));
    }

    @PostMapping
    public ApiResponse<GroupVO> create(@RequestHeader("X-User-Id") Long userId,
                                       @RequestBody Map<String, String> body) {
        return ApiResponse.ok(collectionService.createGroup(userId, body.get("name")));
    }

    @GetMapping("/items")
    public ApiResponse<List<ItemVO>> items(@RequestHeader("X-User-Id") Long userId,
                                           @RequestParam(required = false) Long groupId) {
        return ApiResponse.ok(collectionService.items(userId, groupId));
    }

    @PostMapping("/{groupId}/items")
    public ApiResponse<Map<String, Object>> add(@RequestHeader("X-User-Id") Long userId,
                                                @PathVariable Long groupId,
                                                @RequestBody Map<String, Object> body) {
        Long lineupId = Long.valueOf(String.valueOf(body.get("lineupId")));
        Long itemId = collectionService.addItem(userId, groupId, lineupId);
        return ApiResponse.ok(Map.of("itemId", itemId));
    }

    @DeleteMapping("/items/{itemId}")
    public ApiResponse<Void> remove(@RequestHeader("X-User-Id") Long userId,
                                    @PathVariable Long itemId) {
        collectionService.removeItem(userId, itemId);
        return ApiResponse.ok();
    }

    @GetMapping("/contains")
    public ApiResponse<Map<String, Object>> contains(@RequestHeader("X-User-Id") Long userId,
                                                     @RequestParam Long lineupId) {
        boolean contains = collectionService.contains(userId, lineupId);
        Map<String, Object> item = collectionService.firstItem(userId, lineupId);
        Map<String, Object> data = new java.util.HashMap<>();
        data.put("contains", contains);
        if (item != null) {
            data.put("itemId", item.get("itemId"));
            data.put("groupId", item.get("groupId"));
        }
        return ApiResponse.ok(data);
    }
}
