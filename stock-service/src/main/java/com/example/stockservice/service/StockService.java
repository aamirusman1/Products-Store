package com.example.stockservice.service;

import com.example.orderservice.entity.Order;
import com.example.stockservice.repository.StockRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class StockService {
    private final StockRepository stockRepository;
    public StockService(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    public Mono<String> updateStock(Order order) {
        return stockRepository.findByProductName(order.getProduct())
                .flatMap(stock -> {
                    if (stock.getQuantity() >= order.getQty()) {
                        stock.setQuantity(stock.getQuantity() - order.getQty());
                        return stockRepository.save(stock)
                                .thenReturn("Stock updated for " + order.getProduct());
                    } else {
                        return Mono.just("Insufficient stock for " + order.getProduct());
                    }
                })
                .switchIfEmpty(Mono.just("Product not found: " + order.getProduct()));
    }
}
