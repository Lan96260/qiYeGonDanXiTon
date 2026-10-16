package com.example.qiyegongdan.controller;

import com.example.qiyegongdan.common.ApiResponse;
import com.example.qiyegongdan.dto.MetaDtos;
import com.example.qiyegongdan.entity.CustomField;
import com.example.qiyegongdan.entity.TicketType;
import com.example.qiyegongdan.service.MetaService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MetaController {

    private final MetaService metaService;

    public MetaController(MetaService metaService) {
        this.metaService = metaService;
    }

    // ===== 工单类型 =====
    @GetMapping("/types")
    public ApiResponse<List<TicketType>> listTypes() {
        return ApiResponse.ok(metaService.listTypes());
    }

    @PostMapping("/types")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<TicketType> createType(@Valid @RequestBody MetaDtos.TicketTypeRequest req) {
        return ApiResponse.ok(metaService.createType(req));
    }

    @PutMapping("/types/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<TicketType> updateType(@PathVariable Long id,
                                              @RequestBody MetaDtos.TicketTypeRequest req) {
        return ApiResponse.ok(metaService.updateType(id, req));
    }

    @DeleteMapping("/types/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<Void> deleteType(@PathVariable Long id) {
        metaService.deleteType(id);
        return ApiResponse.ok();
    }

    @PostMapping("/types/{id}/fields")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<TicketType> bindFields(@PathVariable Long id,
                                              @RequestBody MetaDtos.FieldBindRequest req) {
        return ApiResponse.ok(metaService.bindFields(id, req));
    }

    // ===== 自定义字段 =====
    @GetMapping("/fields")
    public ApiResponse<List<CustomField>> listFields() {
        return ApiResponse.ok(metaService.listFields());
    }

    @PostMapping("/fields")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<CustomField> createField(@Valid @RequestBody MetaDtos.CustomFieldRequest req) {
        return ApiResponse.ok(metaService.createField(req));
    }

    @PutMapping("/fields/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<CustomField> updateField(@PathVariable Long id,
                                                @RequestBody MetaDtos.CustomFieldRequest req) {
        return ApiResponse.ok(metaService.updateField(id, req));
    }

    @DeleteMapping("/fields/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ApiResponse<Void> deleteField(@PathVariable Long id) {
        metaService.deleteField(id);
        return ApiResponse.ok();
    }
}