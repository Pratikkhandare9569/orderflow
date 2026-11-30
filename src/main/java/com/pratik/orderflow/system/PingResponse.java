package com.pratik.orderflow.system;

import java.time.Instant;

public record PingResponse(String service, String status, Instant timestamp) {
}
