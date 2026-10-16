package com.example.qiyegongdan.repository;

import com.example.qiyegongdan.entity.CustomField;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomFieldRepository extends JpaRepository<CustomField, Long> {
    Optional<CustomField> findByFieldKey(String fieldKey);
    boolean existsByFieldKey(String fieldKey);
}