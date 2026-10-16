package com.example.qiyegongdan.repository;

import com.example.qiyegongdan.entity.TicketComment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketCommentRepository extends JpaRepository<TicketComment, Long> {
    List<TicketComment> findByTicketIdOrderByCreatedTimeAsc(Long ticketId);
}