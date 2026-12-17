package com.foodfly.repository;

import com.foodfly.entity.SupportTicketEntity;
import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

@ApplicationScoped
public class SupportTicketRepository implements PanacheRepository<SupportTicketEntity> {

    public List<SupportTicketEntity> listAllRecent() {
        return find("ORDER BY createdAt DESC").list();
    }
}
