package com.contentgen.controller;

import com.contentgen.common.result.Result;
import com.contentgen.entity.Content;
import com.contentgen.repository.ContentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.web.bind.annotation.*;

import javax.persistence.criteria.Predicate;
import java.util.*;

@Slf4j
@RestController
@RequestMapping("/contents")
public class ContentController {

    @Autowired
    private ContentRepository contentRepository;

    @GetMapping
    public Result<Map<String, Object>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String platform,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {

        Specification<Content> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (keyword != null && !keyword.isEmpty()) {
                predicates.add(cb.like(root.get("title"), "%" + keyword + "%"));
            }
            if (platform != null && !platform.isEmpty()) {
                predicates.add(cb.equal(root.get("platform"), platform));
            }
            if (status != null && !status.isEmpty()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        var pageRequest = PageRequest.of(page - 1, size,
                Sort.by(Sort.Direction.DESC, "createdAt"));
        var pageResult = contentRepository.findAll(spec, pageRequest);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("list", pageResult.getContent());
        result.put("total", pageResult.getTotalElements());
        result.put("page", page);
        result.put("size", size);
        return Result.success(result, "获取成功");
    }

    @GetMapping("/{id}")
    public Result<Content> get(@PathVariable Long id) {
        return contentRepository.findById(id)
                .map(c -> Result.success(c, "获取成功"))
                .orElse(Result.error("内容不存在"));
    }

    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Long id) {
        if (!contentRepository.existsById(id)) {
            return Result.error("内容不存在");
        }
        contentRepository.deleteById(id);
        return Result.success("删除成功");
    }

    @PutMapping("/{id}")
    public Result<Content> update(@PathVariable Long id, @RequestBody Content updated) {
        return contentRepository.findById(id).map(existing -> {
            if (updated.getTitle() != null) existing.setTitle(updated.getTitle());
            if (updated.getBody() != null) existing.setBody(updated.getBody());
            if (updated.getKeywords() != null) existing.setKeywords(updated.getKeywords());
            if (updated.getStatus() != null) existing.setStatus(updated.getStatus());
            contentRepository.save(existing);
            return Result.success(existing, "更新成功");
        }).orElse(Result.error("内容不存在"));
    }
}
