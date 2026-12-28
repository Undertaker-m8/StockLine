package com.stockline.common.api;

import java.util.Map;

/** Single error format of the API. */
public record ApiError(String code, String message, Map<String, Object> details) {
}
