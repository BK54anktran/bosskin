package com.bosskin.controller.location;

import com.bosskin.dto.location.WorkLocationDTO;
import com.bosskin.entity.account.User;
import com.bosskin.service.location.WorkLocationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Danh mục địa điểm làm việc (V35). Xem: WORK_LOCATION_VIEW; tạo / sửa / xoá: WORK_LOCATION_MANAGE. */
@RestController
@RequestMapping("/api/v1/work-locations")
@RequiredArgsConstructor
public class WorkLocationController {

    private final WorkLocationService service;

    @GetMapping
    public List<WorkLocationDTO.Response> list(
            @RequestParam(defaultValue = "false") boolean includeInactive,
            @AuthenticationPrincipal User user) {
        require(user, "WORK_LOCATION_VIEW");
        service.requireEnabled(user);
        return service.list(user.getCompany().getId(), includeInactive);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkLocationDTO.Response create(@Valid @RequestBody WorkLocationDTO.Upsert req,
                                           @AuthenticationPrincipal User user) {
        require(user, "WORK_LOCATION_VIEW");
        require(user, "WORK_LOCATION_MANAGE");
        service.requireEnabled(user);
        return service.create(user.getCompany().getId(), req);
    }

    @PutMapping("/{id}")
    public WorkLocationDTO.Response update(@PathVariable Long id, @Valid @RequestBody WorkLocationDTO.Upsert req,
                                           @AuthenticationPrincipal User user) {
        require(user, "WORK_LOCATION_VIEW");
        require(user, "WORK_LOCATION_MANAGE");
        service.requireEnabled(user);
        return service.update(id, user.getCompany().getId(), req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @AuthenticationPrincipal User user) {
        require(user, "WORK_LOCATION_VIEW");
        require(user, "WORK_LOCATION_MANAGE");
        service.requireEnabled(user);
        service.delete(id, user.getCompany().getId());
    }

    /** Bù địa điểm đã lưu cho lượt chấm cũ trong khoảng ngày (chỉ điền ô trống). */
    @PostMapping("/backfill")
    public WorkLocationDTO.BackfillResult backfill(@RequestBody WorkLocationDTO.BackfillRequest req,
                                                   @AuthenticationPrincipal User user) {
        require(user, "WORK_LOCATION_VIEW");
        require(user, "WORK_LOCATION_MANAGE");
        Long companyId = service.requireEnabled(user);
        return service.backfillSaved(companyId, req.getFrom(), req.getTo());
    }

    private static void require(User user, String permission) {
        if (user == null || !user.hasPermission(permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "error.permission.denied");
        }
    }
}
