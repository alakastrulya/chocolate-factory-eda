package com.eda.orderservice.web;

import com.eda.orderservice.model.CandyOrder;
import com.eda.orderservice.repository.CandyOrderRepository;
import com.eda.orderservice.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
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

    /**
     * Демо гонки: создаёт count заказов подряд за доли секунды.
     * Каждый заказ — отдельное событие OrderPlaced со своим ключом orderId,
     * они разлетаются по 3 партициям, и склад обрабатывает их параллельно.
     */
    @PostMapping("/burst")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public List<CandyOrder> burst(@RequestBody BurstOrderRequest req) {
        List<CandyOrder> created = new ArrayList<>();
        for (int i = 1; i <= req.count(); i++) {
            created.add(orderService.placeOrder(req.customerName() + " #" + i,
                    req.candyType().toUpperCase(), req.quantity()));
        }
        return created;
    }

    @GetMapping
    public List<CandyOrder> all() {
        return repository.findAll();
    }
}
