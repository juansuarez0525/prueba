package com.bancocordillera.transferencias.infrastructure.exception;

import com.bancocordillera.transferencias.domain.exception.BusinessErrorCode;
import com.bancocordillera.transferencias.domain.exception.BusinessException;
import com.bancocordillera.transferencias.infrastructure.adapter.in.web.dto.ErrorResponse;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.codec.DecodingException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ServerWebExchange;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException ex, ServerWebExchange exchange) {
        HttpStatus status = switch (ex.code()) {
            case IDEMPOTENCY_CONFLICT -> HttpStatus.CONFLICT;
            case SOLICITUD_INVALIDA -> HttpStatus.BAD_REQUEST;
            case OPERACION_NO_AUTORIZADA -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.UNPROCESSABLE_ENTITY;
        };
        return ResponseEntity.status(status).body(error(ex.code().name(), ex.getMessage(), exchange.getRequest().getId()));
    }

    @ExceptionHandler({WebExchangeBindException.class, BindException.class, DecodingException.class, IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> handleValidation(Exception ex, ServerWebExchange exchange) {
        return ResponseEntity.badRequest().body(error(BusinessErrorCode.SOLICITUD_INVALIDA.name(), "Datos inválidos", exchange.getRequest().getId()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, ServerWebExchange exchange) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(error(BusinessErrorCode.OPERACION_NO_AUTORIZADA.name(), "No autorizado", exchange.getRequest().getId()));
    }

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Throwable ex, ServerWebExchange exchange) {
        log.error("Unhandled error traceId={}", exchange.getRequest().getId(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
            .body(error(BusinessErrorCode.ERROR_INFRAESTRUCTURA.name(), "Error interno", exchange.getRequest().getId()));
    }

    private ErrorResponse error(String code, String message, String traceId) {
        return new ErrorResponse(code, message, OffsetDateTime.now(), traceId);
    }
}
