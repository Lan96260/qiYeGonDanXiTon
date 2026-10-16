package com.example.qiyegongdan.repository;

import com.example.qiyegongdan.entity.Ticket;
import com.example.qiyegongdan.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    Optional<Ticket> findByTicketNo(String ticketNo);

    @Query("select max(t.id) from Ticket t")
    Long findMaxId();

    long countByAssigneeIdAndStatus(Long assigneeId, TicketStatus status);

    long countByAssigneeId(Long assigneeId);
}