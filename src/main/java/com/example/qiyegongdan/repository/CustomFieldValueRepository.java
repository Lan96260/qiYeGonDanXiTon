package com.example.qiyegongdan.repository;

import com.example.qiyegongdan.entity.CustomFieldValue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CustomFieldValueRepository extends JpaRepository<CustomFieldValue, Long> {
    List<CustomFieldValue> findByTicketId(Long ticketId);
}