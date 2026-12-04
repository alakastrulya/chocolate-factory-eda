package com.eda.orderservice.web;

import com.eda.orderservice.model.CandyOrder;
import com.eda.orderservice.repository.CandyOrderRepository;
import com.eda.orderservice.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CandyOrderRepository repository;

    public OrderController(OrderService orderService, CandyOrderRepository repository) {
        this.orderService = orderService;
        this.repository = repository;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public CandyOrder place(@RequestBody PlaceOrderRequest req) {
        return orderService.placeOrder(req.customerName(), req.candyType().toUpperCase(), req.quantity());
    }

    @GetMapping
    public List<CandyOrder> all() {
        return repository.findAll();
    }
}
