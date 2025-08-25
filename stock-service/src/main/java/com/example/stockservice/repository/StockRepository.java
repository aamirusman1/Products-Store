package com.example.stockservice.repository;

import com.example.stockservice.Entity.Stock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface StockRepository extends ReactiveCrudRepository<Stock,Long> {
    Mono<Stock> findByProductName(String productName);
}
