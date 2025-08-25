package com.example.orderservice.service;

import com.example.orderservice.entity.Order;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Service
public class OrderService {

    public final WebClient webClient;

    public OrderService(WebClient.Builder builder) {
        this.webClient = builder.baseUrl("http://localhost:8082").build();
    }

    public Mono<String> placeOrder(Order order) {
        return webClient.post()
                .uri("/stock/update")
                .bodyValue(order)
                .retrieve()
                .bodyToMono(String.class)
                .map(response -> "Order placed: " + order.getOrderId() + ", Stock Response: " + response);
    }

}
