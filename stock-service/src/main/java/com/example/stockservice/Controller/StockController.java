package com.example.stockservice.Controller;

import com.example.orderservice.entity.Order;
import com.example.stockservice.service.StockService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/stock")
public class StockController {
    private final StockService stockService;

    public StockController(StockService stockService) {
        this.stockService = stockService;
    }

    @PostMapping("/update")
    public Mono<String> updateStock(@RequestBody Order order) {
        return stockService.updateStock(order);
    }
}
