package com.eda.orderservice.web;

import com.eda.orderservice.model.CandyOrder;
import com.eda.orderservice.replication.ReplicaReader;
import com.eda.orderservice.repository.CandyOrderRepository;
import com.eda.orderservice.service.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;
    private final CandyOrderRepository repository;
    private final ReplicaReader replicaReader;

    public OrderController(OrderService orderService, CandyOrderRepository repository,
                           ReplicaReader replicaReader) {
        this.orderService = orderService;
        this.repository = repository;
        this.replicaReader = replicaReader;
    }

    /**
     * Создать заказ. В заголовке ответа X-Commit-LSN — позиция журнала primary
     * после коммита. Если передать её в отчёт (?minLsn=...), отчёт гарантированно
     * увидит этот заказ: либо реплика уже догнала, либо чтение уйдёт на primary.
     */
    @PostMapping
    public ResponseEntity<CandyOrder> place(@RequestBody PlaceOrderRequest req) {
        CandyOrder order = orderService.placeOrder(req.customerName(), req.candyType().toUpperCase(),
                req.quantity(), req.priority());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("X-Commit-LSN", replicaReader.currentPrimaryLsn())
                .body(order);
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
                    req.candyType().toUpperCase(), req.quantity(), "NORMAL"));
        }
        return created;
    }

    /** Один заказ — всегда с PRIMARY: клиент должен видеть свою только что сделанную запись. */
    @GetMapping("/{id}")
    public ResponseEntity<CandyOrder> one(@PathVariable Long id) {
        return repository.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Все заказы или только заказы одного клиента (?customer=...) — по индексу candy_orders_customer_idx. */
    @GetMapping
    public List<CandyOrder> all(@RequestParam(required = false) String customer) {
        return customer == null ? repository.findAll() : repository.findByCustomerName(customer);
    }
}
