package com.foodordering.ordergenerator.service;

public record PublishResult(boolean confirmed, boolean returned, String failureReason) {
    public boolean isAcceptedAndRoutable() {
        return confirmed && !returned;
    }

    public static PublishResult accepted() {
        return new PublishResult(true, false, "");
    }

    public static PublishResult failed(String reason) {
        return new PublishResult(false, false, reason);
    }

    public static PublishResult returned(String reason) {
        return new PublishResult(true, true, reason);
    }
}
