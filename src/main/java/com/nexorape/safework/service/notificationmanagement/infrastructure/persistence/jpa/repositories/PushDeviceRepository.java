package com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories;
import com.nexorape.safework.service.notificationmanagement.domain.model.entities.PushDevice;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PushDeviceRepository extends JpaRepository<PushDevice,String> {
    List<PushDevice> findByUserIdOrderByRegisteredAtDesc(Long userId);
}
