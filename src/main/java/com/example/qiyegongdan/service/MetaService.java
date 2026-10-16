package com.example.qiyegongdan.service;

import com.example.qiyegongdan.dto.MetaDtos;
import com.example.qiyegongdan.entity.CustomField;
import com.example.qiyegongdan.entity.TicketType;
import com.example.qiyegongdan.enums.FieldDataType;
import com.example.qiyegongdan.exception.BusinessException;
import com.example.qiyegongdan.repository.CustomFieldRepository;
import com.example.qiyegongdan.repository.TicketTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/** 元数据管理：工单类型、自定义字段 */
@Service
public class MetaService {

    private final TicketTypeRepository typeRepository;
    private final CustomFieldRepository fieldRepository;
    private final OperationLogService logService;

    public MetaService(TicketTypeRepository typeRepository, CustomFieldRepository fieldRepository,
                       OperationLogService logService) {
        this.typeRepository = typeRepository;
        this.fieldRepository = fieldRepository;
        this.logService = logService;
    }

    // ===== 工单类型 =====
    public List<TicketType> listTypes() {
        return typeRepository.findAll();
    }

    @Transactional
    public TicketType createType(MetaDtos.TicketTypeRequest req) {
        if (typeRepository.existsByName(req.name())) {
            throw new BusinessException("工单类型已存在");
        }
        TicketType t = new TicketType();
        t.setName(req.name());
        t.setDescription(req.description());
        t.setActive(req.active() == null || req.active());
        typeRepository.save(t);
        logService.log(null, "CREATE_TYPE", "TICKET_TYPE", t.getId(), "创建类型: " + t.getName());
        return t;
    }

    @Transactional
    public TicketType updateType(Long id, MetaDtos.TicketTypeRequest req) {
        TicketType t = typeRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "工单类型不存在"));
        t.setName(req.name());
        t.setDescription(req.description());
        if (req.active() != null) t.setActive(req.active());
        typeRepository.save(t);
        return t;
    }

    @Transactional
    public void deleteType(Long id) {
        typeRepository.deleteById(id);
    }

    /** 为某工单类型绑定适用的自定义字段 */
    @Transactional
    public TicketType bindFields(Long typeId, MetaDtos.FieldBindRequest req) {
        TicketType t = typeRepository.findById(typeId)
                .orElseThrow(() -> new BusinessException(404, "工单类型不存在"));
        List<CustomField> fields = new ArrayList<>();
        if (req.fieldIds() != null) {
            fields = fieldRepository.findAllById(req.fieldIds());
        }
        t.setCustomFields(fields);
        typeRepository.save(t);
        return t;
    }

    // ===== 自定义字段 =====
    public List<CustomField> listFields() {
        return fieldRepository.findAll();
    }

    @Transactional
    public CustomField createField(MetaDtos.CustomFieldRequest req) {
        if (fieldRepository.existsByFieldKey(req.fieldKey())) {
            throw new BusinessException("字段标识已存在");
        }
        CustomField f = new CustomField();
        f.setName(req.name());
        f.setFieldKey(req.fieldKey());
        f.setDataType(req.dataType() != null
                ? FieldDataType.valueOf(req.dataType().toUpperCase()) : FieldDataType.TEXT);
        f.setRequired(req.required() != null && req.required());
        f.setOptions(req.options());
        f.setActive(req.active() == null || req.active());
        fieldRepository.save(f);
        return f;
    }

    @Transactional
    public CustomField updateField(Long id, MetaDtos.CustomFieldRequest req) {
        CustomField f = fieldRepository.findById(id)
                .orElseThrow(() -> new BusinessException(404, "自定义字段不存在"));
        f.setName(req.name());
        f.setFieldKey(req.fieldKey());
        if (req.dataType() != null) f.setDataType(FieldDataType.valueOf(req.dataType().toUpperCase()));
        if (req.required() != null) f.setRequired(req.required());
        if (req.options() != null) f.setOptions(req.options());
        if (req.active() != null) f.setActive(req.active());
        fieldRepository.save(f);
        return f;
    }

    @Transactional
    public void deleteField(Long id) {
        fieldRepository.deleteById(id);
    }
}