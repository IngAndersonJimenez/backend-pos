package com.codevision.pos.web.dto.generic;

import java.time.Instant;

public record ApiErrorResponse(Instant timestamp, int status, String error, String message, String path) { }
