package com.eda.warehouseservice.repository;

import com.eda.warehouseservice.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {
    Optional<Reservation> findByOrderId(Long orderId);
    boolean existsByOrderId(Long orderId);
}
