package com.eda.orderservice.repository;

import com.eda.orderservice.model.CandyOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CandyOrderRepository extends JpaRepository<CandyOrder, Long> {

    /** Spring Data строит запрос по имени: SELECT ... WHERE customer_name = ? */
    List<CandyOrder> findByCustomerName(String customerName);
}
