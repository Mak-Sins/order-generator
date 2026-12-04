package com.foodordering.ordergenerator.service;

@FunctionalInterface
public interface OrderMessagePublisher {
    PublishResult publish(byte[] body) throws InterruptedException;
}
