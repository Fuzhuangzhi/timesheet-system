package com.timesheet.repo;

import com.timesheet.domain.WechatTicket;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WechatTicketRepository extends JpaRepository<WechatTicket, Long> {
}
